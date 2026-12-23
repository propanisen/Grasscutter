#!/usr/bin/env python3
"""Writes src/main/resources/quests/story_quest_accept_conditions.json.

The 7.x data chains the steps of a quest in list order. Older community data still has the real
start conditions, where steps run side by side and unused ones never start. This takes them for the
Story Quests that are opened with a Story Key and for the Tribal Chronicles. A main quest is only
taken as a whole: every step of today must be in the old data with a real start condition. The first step of a quest keeps what it has now.

Usage: story-quest-conditions.py <ExcelBinOutput of today> <old QuestExcelConfigData.json>...
The first old file that fits a main quest wins.
"""
import collections
import json
import pathlib
import sys

UNUSED = {"QUEST_COND_NONE", "QUEST_COND_UNKNOWN"}
OUT = pathlib.Path(__file__).parent.parent / "src/main/resources/quests/story_quest_accept_conditions.json"


def by_main(path):
    mains = collections.defaultdict(dict)
    for quest in json.loads(pathlib.Path(path).read_text()):
        mains[quest["mainId"]][quest["subId"]] = quest
    return mains


def conds(quest, key):
    return [c for c in quest.get(key) or [] if c.get("type")]


def why_not(now, old):
    first = min(now.values(), key=lambda q: q["order"])["subId"]
    for sub, quest in now.items():
        if sub not in old:
            return f"{sub} is new"
        accept = conds(old[sub], "acceptCond")
        if sub != first and (not accept or any(c["type"] in UNUSED for c in accept)):
            return f"{sub} has no condition"
        for c in accept:
            if c["type"] == "QUEST_COND_STATE_EQUAL" and sub != first:
                if c["param"][0] // 100 == quest["mainId"] and c["param"][0] not in now:
                    return f"{sub} waits for the missing {c['param'][0]}"
    return None


def main():
    excel = pathlib.Path(sys.argv[1])
    chapters = {r["chapterId"] for n in ("PersonalLine", "TribalQuestChapter")
                for r in json.loads((excel / f"{n}ExcelConfigData.json").read_text())}
    now = by_main(excel / "QuestExcelConfigData.json")
    olds = [by_main(p) for p in sys.argv[2:]]
    rows, taken, left = [], [], []
    for m in sorted(json.loads((excel / "MainQuestExcelConfigData.json").read_text()), key=lambda m: m["id"]):
        if m.get("chapterId") not in chapters or m["id"] not in now:
            continue
        steps = now[m["id"]]
        reasons = [why_not(steps, o.get(m["id"], {})) for o in olds]
        if None not in reasons:
            left.append(f"{m['id']}: {reasons[0]}")
            continue
        old = olds[reasons.index(None)][m["id"]]
        taken.append(m["id"])
        first = min(steps.values(), key=lambda q: q["order"])["subId"]
        for sub in sorted(steps):
            if sub == first:
                continue
            row = {"subId": sub, "acceptCondComb": old[sub].get("acceptCondComb") or "LOGIC_NONE",
                   "acceptCond": [{"type": c["type"], "param": c["param"][:2], "param_str": c.get("param_str", "")}
                                  for c in conds(old[sub], "acceptCond")]}
            for comb in ("finishCondComb", "failCondComb"):
                # Any one condition is enough by default, so LOGIC_OR changes nothing.
                if old[sub].get(comb, "LOGIC_OR") != "LOGIC_OR" and not steps[sub].get(comb):
                    row[comb] = old[sub][comb]
            rows.append(row)
    OUT.write_text("[\n" + ",\n".join(json.dumps(r, separators=(",", ":")) for r in rows) + "\n]\n")
    print(f"{len(rows)} steps of {len(taken)} main quests: {taken}\nleft: ", *left, sep="\n  ")


main()
