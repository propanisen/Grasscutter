#!/usr/bin/env python3
"""Derive src/main/resources/quests/rollback_branch_derived.json.

Some quest steps roll their quest back when they finish (QUEST_EXEC_ROLLBACK_QUEST). They are
retry branches: in the 3.7 data such a step starts when the step before it fails, and the next
step starts when the step before it is finished. The 7.2 data chains every step to the one
before it in order, so the retry branch sits in the main chain: the next step waits for it, and
finishing it throws the quest back. Snezhnaya Act I looped at 701139 this way.

For every such chain P -> R (rollback) -> N, where R waits only for P to finish and N only for R:
- if the 3.7 table has R and N with real conditions the server knows, they are used;
- otherwise N waits for P to finish, and R for P to fail when P can fail at all.

Usage: rollback-branch-derive.py <7.2 QuestExcelConfigData.json> [<3.7 QuestExcelConfigData.json>]
"""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
QUEST_COND = ROOT / "src/main/java/emu/grasscutter/game/quest/enums/QuestCond.java"
OUT = ROOT / "src/main/resources/quests/rollback_branch_derived.json"


def known_conds():
    return set(re.findall(r"^\s*(QUEST_COND_[A-Z0-9_]+)\s*\(", QUEST_COND.read_text(), re.M))


def state_waits(q):
    conds = [c for c in q.get("acceptCond", []) if c.get("type")]
    if len(conds) != 1 or conds[0]["type"] != "QUEST_COND_STATE_EQUAL":
        return None
    p = conds[0].get("param", [])
    return p[0] if len(p) >= 2 and p[1] == 3 and p[0] > 0 else None


def rollback(q):
    return any(e.get("type") == "QUEST_EXEC_ROLLBACK_QUEST" for e in q.get("finishExec", []))


def cond(sub, state):
    return {"type": "QUEST_COND_STATE_EQUAL", "param": [sub, state], "param_str": ""}


def from_37(q37, ids, known):
    if q37 is None:
        return None
    conds = [c for c in q37.get("acceptCond", []) if c.get("type")]
    if not conds:
        return None
    out = []
    for c in conds:
        if c["type"] not in known or c["type"] in ("QUEST_COND_UNKNOWN", "QUEST_COND_NONE"):
            return None
        param = list(c.get("param", []))[:2]
        if c["type"] == "QUEST_COND_STATE_EQUAL" and param and param[0] not in ids:
            return None
        out.append({"type": c["type"], "param": param, "param_str": c.get("param_str", "")})
    return out, q37.get("acceptCondComb") or "LOGIC_NONE"


def main():
    rows = {q["subId"]: q for q in json.load(open(sys.argv[1]))}
    old = {}
    if len(sys.argv) > 2:
        old = {q.get("subId"): q for q in json.load(open(sys.argv[2])) if q.get("subId")}
    known = known_conds()
    ids = set(rows)
    waiters = {}
    for sub, q in rows.items():
        w = state_waits(q)
        if w:
            waiters.setdefault(w, []).append(sub)
    entries = []
    for r, q in sorted(rows.items()):
        if not rollback(q):
            continue
        p = state_waits(q)
        if not p or rows.get(p, {}).get("mainId") != q.get("mainId"):
            continue
        if rollback(rows[p]):
            # Later steps of a run of retry branches keep their condition: what starts them is
            # not known, and behind a branch that rolls back they never run.
            pass
        else:
            real_r = from_37(old.get(r), ids, known)
            if real_r:
                r_cond, r_comb = real_r
            elif any(c.get("type") for c in rows[p].get("failCond", [])):
                r_cond, r_comb = [cond(p, 4)], "LOGIC_NONE"
            else:
                r_cond = None
            if r_cond and r_cond != [cond(p, 3)]:
                entries.append(
                    {"subId": r, "after": p, "acceptCondComb": r_comb, "acceptCond": r_cond}
                )
        # The step after the branch (or after a run of branches) waits for the last step
        # before them.
        base, seen_chain = p, {r}
        while base in rows and rollback(rows[base]) and base not in seen_chain:
            seen_chain.add(base)
            base = state_waits(rows[base])
        if not base or base not in rows or rows[base].get("mainId") != q.get("mainId"):
            continue
        for n in waiters.get(r, []):
            if rows[n].get("mainId") != q.get("mainId") or rollback(rows[n]):
                continue
            real_n = from_37(old.get(n), ids, known)
            n_cond, n_comb = real_n if real_n else ([cond(base, 3)], "LOGIC_NONE")
            if any(c["type"] == "QUEST_COND_STATE_EQUAL" and c["param"][0] == r for c in n_cond):
                continue
            entries.append({"subId": n, "after": r, "acceptCondComb": n_comb, "acceptCond": n_cond})
    entries.sort(key=lambda e: e["subId"])
    seen = set()
    for e in entries:
        assert e["subId"] not in seen, e
        seen.add(e["subId"])
    OUT.write_text("[\n" + ",\n".join(json.dumps(e, separators=(",", ":")) for e in entries) + "\n]\n")
    print(f"{OUT.name}: {len(entries)} entries")


if __name__ == "__main__":
    main()
