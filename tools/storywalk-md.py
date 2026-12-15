#!/usr/bin/env python3
"""Writes the story walk lists: storywalk-archon.md, -story.md and -world.md for the wiki.

Every main quest of the type with every step id, in the order the story walk finished them, and a
mark for how each step went. Inputs:

    build/story-walk-from.json   from StoryWalkFromChapterTest (the walk and its journal)
    build/unplayable-quests.json from UnplayableQuestsExportTest (all main quests, missing scripts)
    src/main/resources/quests/   the start condition fixes of the server

Run after a walk that started from the prologue or from a snapshot made that way:

    GRASSCUTTER_STORY_FROM=snapshot:story GRASSCUTTER_STORY_SAVE=story ./gradlew test ...
    GRASSCUTTER_UNPLAYABLE_EXPORT=1 ./gradlew test --tests '*UnplayableQuestsExportTest'
    python3 tools/storywalk-md.py <resources dir> [build/story-walk-from.json]
        [build/unplayable-quests.json] [build/lists]
    python3 tools/wiki-build.py <checkout of Grasscutter.wiki> build/lists
"""
import json
import os
import sys

RES = sys.argv[1]
WALK = sys.argv[2] if len(sys.argv) > 2 else "build/story-walk-from.json"
UNPLAYABLE = sys.argv[3] if len(sys.argv) > 3 else "build/unplayable-quests.json"
OUT = sys.argv[4] if len(sys.argv) > 4 else "build/lists"
FIXES = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src/main/resources/quests")


def load(path):
    with open(path, encoding="utf-8") as f:
        return json.load(f)


os.makedirs(OUT, exist_ok=True)
walk = load(WALK)
unplayable = load(UNPLAYABLE)
text = load(os.path.join(RES, "TextMap/TextMapEN.json"))
excel = os.path.join(RES, "ExcelBinOutput")
quests = {q["subId"]: q for q in load(os.path.join(excel, "QuestExcelConfigData.json"))}
main_excel = {m["id"]: m for m in load(os.path.join(excel, "MainQuestExcelConfigData.json"))}
chapters = {c["id"]: c for c in load(os.path.join(excel, "ChapterExcelConfigData.json"))}


def name(hash_value, fallback="(no name)"):
    value = text.get(str(hash_value or 0), "").strip()
    value = " ".join(value.replace("|", "/").split())
    if not value or value.startswith("#") or value.startswith("$"):
        return fallback
    return value if len(value) <= 80 else value[:77] + "..."


# Steps whose start condition the server repairs, applied in the server's order
# (RestoredAcceptConditions.apply): restored tables replace, bypass tables only replace a
# condition on the step they name.
def names(entry):
    conds = entry.get("acceptCond") or []
    return bool(conds) and all(c.get("type") not in (None, "QUEST_COND_UNKNOWN", "QUEST_COND_NONE") for c in conds)


accept = {sub: list(q.get("acceptCond") or []) for sub, q in quests.items()}
repaired = set()


def restore(file):
    for entry in load(os.path.join(FIXES, file)):
        if entry["subId"] in accept and names(entry):
            accept[entry["subId"]] = entry["acceptCond"]
            repaired.add(entry["subId"])


def bypass(file):
    for entry in load(os.path.join(FIXES, file)):
        sub, after = entry["subId"], entry.get("after", 0)
        if sub not in accept or not names(entry) or after <= 0:
            continue
        if any(c.get("type") == "QUEST_COND_STATE_EQUAL" and (c.get("param") or [0])[0] == after for c in accept[sub]):
            accept[sub] = entry["acceptCond"]
            repaired.add(sub)


for file in ("restored_accept_conditions.json", "restored_accept_conditions_5_0.json", "restored_accept_conditions_6_5.json"):
    restore(file)
for file in ("dead_step_bypass_5_0.json", "talk_deadlock_6_5.json", "talk_deadlock_derived.json", "state_deadlock_derived.json"):
    bypass(file)
restore("order_gap_derived.json")

# The walk: finished steps in order, the state of every started main quest, and where it stopped.
order = {}
how = {}
for index, step in enumerate(walk["steps"]):
    order[step["sub"]] = index
    how[step["sub"]] = step["how"]
states = {int(main): {int(s): v for s, v in subs.items()} for main, subs in walk["states"].items()}
waiting = {int(s) for s in walk.get("waiting", {})}
unfinishable = {int(s) for s in walk.get("unfinishable", {})}
finished_mains = set(walk.get("finishedMains", []))

steps_of = {}
for sub, q in quests.items():
    steps_of.setdefault(q.get("mainId", sub // 100), []).append(sub)

MARK = {"done": "", "forced": "!", "unplayable": "*", "seeded": "^"}


def step_mark(main, sub):
    mark = ""
    if sub in how:
        mark = MARK.get(how[sub], "")
    else:
        state = states.get(main, {}).get(sub)
        if sub in unfinishable:
            mark = "✗"
        elif state == 2:
            mark = "⏸" if sub in waiting else "…"
        elif state == 4:
            mark = "✗"
        elif main in states:
            mark = "-"
        elif str(sub) in info[main]["unplayable"]:
            mark = "*"
    if sub in repaired:
        mark += "#"
    return f"{sub}{mark}"


info = {m["id"]: m for m in unplayable["mains"]}


def first_seen(main):
    seen = [order[s] for s in steps_of.get(main, []) if s in order]
    return min(seen) if seen else None


def status(main):
    if main not in states:
        return "🚫" if info[main].get("blocked") else "⬜"
    if main in finished_mains:
        return "✅"
    if any(s in waiting for s in steps_of.get(main, [])):
        return "⏸"
    return "🔸"


def main_title(main):
    """The quest's title; quests without one (most of the prologue) show their first step."""
    title_hash = info[main].get("titleHash") or main_excel.get(main, {}).get("titleTextMapHash")
    title = name(title_hash, "")
    if title:
        return title
    for sub in sorted(steps_of.get(main, []), key=lambda s: (quests[s].get("order", 0), s)):
        desc = name(quests[sub].get("descTextMapHash"), "")
        if desc:
            return f"(no title; first step: {desc})"
    return "(no title)"


def chapter_of(main):
    m = main_excel.get(main, {})
    return m.get("chapterId") or info[main].get("series") or 0


def step_ids(main):
    subs = steps_of.get(main, [])
    played = sorted((s for s in subs if s in order), key=order.get)
    rest = sorted((s for s in subs if s not in order), key=lambda s: (quests[s].get("order", 0), s))
    return ", ".join(step_mark(main, s) for s in played + rest)


LEGEND = """Marks after a step id:

| Mark | Meaning |
| --- | --- |
| (none) | played: the walk did what the step asks, as the client reports it |
| `*` | skipped: its scene scripts are missing on this server, so it is skipped in the game too ([list](unplayable-quests.md)) |
| `!` | forced: the walk finished it like the `quest finish` command, because it needs a fight or a scene the walk cannot play; in the game the player does it |
| `#` | the server repairs its start condition (from older game data or derived, see [details](dev/quest-data-gaps.md)) |
| `^` | marked finished by the chapter seed, not played |
| `⏸` | the walk stopped here: the step runs, but nothing the walk can do finishes it |
| `…` | runs, waits for something else |
| `✗` | failed, or cannot be finished even by command |
| `-` | not started in a started quest: another branch, or after the stop |

Quest status: ✅ finished · ⏸ stopped there · 🔸 started, not finished · ⬜ not reached ·
🚫 switched off: a world quest with at least one step that needs server data no resource pack has (scene scripts of a domain or area, or a group script). The server does not start it because no other quest, unlock or special reward depends on it. Which step and why: [unplayable-quests.md](unplayable-quests.md).
"""


def write(kind, file, title, intro, by_chapter):
    mains = [m for m in info if info[m]["type"] == kind]
    reached = sorted((m for m in mains if first_seen(m) is not None), key=first_seen)
    rest = sorted((m for m in mains if first_seen(m) is None), key=lambda m: (chapter_of(m), m))
    counts = {}
    for m in mains:
        counts[status(m)] = counts.get(status(m), 0) + 1
    lines = [
        f"# {title}",
        "",
        intro,
        "",
        f"Generated by `tools/storywalk-md.py` from the story walk of {walk['savedAt'][:10]} "
        f"(started from {walk['startedFrom']}, {len(walk['steps'])} steps finished, "
        f"Adventure Rank {walk['rank']} at the end). Do not edit by hand; run the tool after a walk.",
        "",
        "| Status | Main quests |",
        "| --- | --- |",
    ]
    for mark in ("✅", "⏸", "🔸", "⬜", "🚫"):
        if counts.get(mark):
            lines.append(f"| {mark} | {counts[mark]} |")
    lines += ["", LEGEND]
    groups = []
    if by_chapter:
        seen = {}
        for m in reached + rest:
            seen.setdefault(chapter_of(m), []).append(m)
        groups = list(seen.items())
    else:
        groups = [("Reached by the walk, in the order played", reached), ("Not reached", rest)]
    for key, members in groups:
        if not members:
            continue
        if by_chapter:
            heading = f"Chapter {key}" if key else "Without chapter"
            titled = [m for m in members if not main_title(m).startswith("(no title")]
            if titled:
                heading += f": {main_title(titled[0])}"
                if len(titled) > 1:
                    heading += f" to {main_title(titled[-1])}"
        else:
            heading = key
        lines += [f"## {heading}", "", "| | Id | Main quest | Steps |", "| --- | --- | --- | --- |"]
        for m in members:
            lines.append(f"| {status(m)} | {m} | {main_title(m)} | {step_ids(m)} |")
        lines.append("")
    path = os.path.join(OUT, file)
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines).rstrip() + "\n")
    print(path, counts)


write(
    "AQ",
    "storywalk-archon.md",
    "Story walk: Archon Quests",
    "Every Archon Quest of the 7.2 data with all its step ids, grouped by chapter, chapters in the "
    "order the walk reached them. The walk plays the server's side only: it cannot see fights, "
    "scene scripts or the client. Tested in the game is only what [story.md](story.md) says.",
    True,
)
write(
    "LQ",
    "storywalk-story.md",
    "Story walk: Story Quests",
    "Every Story Quest (character and other story lines) with all its step ids, in the order the "
    "walk reached them. The walk spends a Story Key as soon as a quest can be unlocked.",
    False,
)
write(
    "WQ",
    "storywalk-world.md",
    "Story walk: world quests",
    "Every world quest with all its step ids, in the order the walk reached them. The walk only "
    "takes world quests that start on their own or by talking to someone; commissions and "
    "quests behind a puzzle or an exploration goal stay unreached.",
    False,
)
