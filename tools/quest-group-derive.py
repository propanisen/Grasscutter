#!/usr/bin/env python3
"""Find the scene group a quest step needs, for steps whose start actions no data set has.

The client data of the newer games has no start actions, so nothing loads the enemies of many
steps. The group scripts show which one it is. A step gets a group when

  * it waits for a notify that the script of exactly one group sends,
  * that group is only loaded on request (dynamic_load) and no known action loads it, and
  * a step of the same main quest drops the group again.

usage: quest-group-derive.py <resource pack>    writes src/main/resources/quests/restored_execs_scripts.json
"""
import collections
import glob
import json
import os
import re
import sys

NOTIFY = "QUEST_CONTENT_LUA_NOTIFY"
REGISTER = {"QUEST_EXEC_REGISTER_DYNAMIC_GROUP", "QUEST_EXEC_REGISTER_DYNAMIC_GROUP_ONLY"}
UNREGISTER = "QUEST_EXEC_UNREGISTER_DYNAMIC_GROUP"
LISTS = ("beginExec", "finishExec", "failExec")


def read(path):
    with open(path, errors="replace") as f:
        return f.read()


def group_ids(action):
    return {int(n) for n in re.findall(r"\d{6,}", str(action.get("param")))}


def main():
    pack = sys.argv[1]
    here = os.path.dirname(os.path.abspath(__file__))
    out_dir = os.path.join(here, "..", "src", "main", "resources", "quests")

    dynamic, senders, scene_of = set(), collections.defaultdict(set), {}
    for path in glob.glob(f"{pack}/Scripts/Scene/*/scene*_block*.lua"):
        for line in read(path).splitlines():
            m = re.search(r"\bid\s*=\s*(\d{6,})", line)
            if m and "dynamic_load = true" in line:
                dynamic.add(int(m[1]))
    for path in glob.glob(f"{pack}/Scripts/Scene/*/scene*_group*.lua"):
        text = read(path)
        if "AddQuestProgress" not in text:
            continue
        scene, group = map(int, re.search(r"scene(\d+)_group(\d+)\.lua", path).groups())
        scene_of[group] = scene
        names = re.findall(r'AddQuestProgress\(\s*context\s*,\s*"([^"]+)"', text)
        names += re.findall(r'param_str\d*\s*=\s*"([^"]+)"', text)
        for name in names:
            senders[name].add(group)

    quests = json.loads(read(f"{pack}/ExcelBinOutput/QuestExcelConfigData.json"))
    entries = list(quests)
    begun = set()
    for name in ("restored_execs_6_5.json", "restored_execs_manual.json"):
        table = json.loads(read(os.path.join(out_dir, name)))
        entries += table
        begun |= {e["subId"] for e in table if e.get("beginExec")}

    loaded, dropped = set(), collections.defaultdict(set)
    main_of = {q["subId"]: q["mainId"] for q in quests}
    for entry in entries:
        for name in LISTS:
            for action in entry.get(name) or []:
                if action.get("type") in REGISTER:
                    loaded |= group_ids(action)
                elif action.get("type") == UNREGISTER:
                    for group in group_ids(action):
                        dropped[group].add(main_of.get(entry["subId"]))

    result = []
    for quest in quests:
        if quest["subId"] in begun or any(a.get("type") for a in quest.get("beginExec") or []):
            continue
        needed = set()
        for cond in quest.get("finishCond") or []:
            if cond.get("type") == NOTIFY:
                groups = senders.get(cond.get("param_str"), set())
                if groups <= dynamic and not groups & loaded:
                    needed |= groups
        if len(needed) != 1:
            continue
        group = needed.pop()
        if quest["mainId"] in dropped[group]:
            action = {
                "type": "QUEST_EXEC_REGISTER_DYNAMIC_GROUP",
                "param": [str(scene_of[group]), str(group)],
                "param_str": "",
            }
            result.append({"subId": quest["subId"], "beginExec": [action]})

    result.sort(key=lambda e: e["subId"])
    lines = ",\n".join(json.dumps(e, separators=(",", ":")) for e in result)
    with open(os.path.join(out_dir, "restored_execs_scripts.json"), "w") as f:
        f.write(f"[\n{lines}\n]\n")
    print(len(result), "steps")


if __name__ == "__main__":
    main()
