#!/usr/bin/env python3
"""Builds the server's hangout tables under src/main/resources/quests.

hangout_accept_conditions.json: start conditions of the hangout quest steps. The 7.x quest table
chains the steps in order and lost the branches; an older community table still has them.
The table has only fillers for five chapters (Kaeya, Layla, Faruzan, Kaveh, Lynette). There the steps
keep the order of the 7.x table, and the sections are linked by a derived rule: the last step of a
section finishes on one save point per following section, in the order of the section list. In the
chapters whose real conditions are known the rule holds for 25 of 29 branches; the four others
number their save points in an older way. A step in the middle of a section without a condition follows the
step before it.
hangouts.json: per hangout chapter the heart attempts, the ending of the story graph each ending
save point stands for, and the save points of failed runs.

Usage: hangout-derive.py <resource pack> <quest table with start conditions> <BinOutput/Coop dir>
"""
import collections
import glob
import json
import os
import sys

NEVER = 99902  # the placeholder quest of steps the game no longer uses
OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   'src/main/resources/quests')
SAVE = 'QUEST_COND_MAIN_COOP_ENTER_SAVE_POINT'
CONTENT = 'QUEST_CONTENT_MAIN_COOP_ENTER_SAVE_POINT'


def load(path):
    with open(path, encoding='utf-8') as f:
        return json.load(f)


def conds(row, key):
    return [c for c in row.get(key) or [] if c.get('type')]


def derive(chapter, steps, mains, saves, points, series):
    """Start conditions of the first step of every section, for chapters without real ones."""
    state = lambda q: {'type': 'QUEST_COND_STATE_EQUAL', 'param': [q, 3], 'param_str': ''}
    out = {}
    entry = {}
    for m, c in series.items():
        if c == chapter:
            own = [q for q in steps if steps[q]['mainId'] == m]
            entry[m] = min(own, key=lambda q: steps[q]['order'])
    start = next(p['acceptQuest'] for p in points
                 if p['chapterId'] == chapter and p['type'] == 'POINT_START')
    out[start] = {'acceptCond': [{'type': 'QUEST_COND_MAIN_COOP_START', 'param': [chapter, 0],
                                  'param_str': ''}]}
    for m in entry:
        after = mains[m].get('suggestTrackMainQuestList') or []
        last = [s['subId'] for s in mains[m]['subQuests'] if s.get('finishParent')]
        if not after or len(last) != 1:
            if after:
                print('  section', m, 'has several last steps', last)
            continue
        sp = [c['param'][1] for c in conds(steps[last[0]], 'finishCond') if c['type'] == CONTENT
              and not saves.get(c['param'][1], {}).get('isEnd')]
        if len(after) > 1 and len(sp) != len(after):
            print('  section', m, after, 'does not match save points', sp)
            continue
        for i, follow in enumerate(after):
            row = {'acceptCond': [state(last[0])]}
            if len(sp) == len(after):
                row['acceptCondComb'] = 'LOGIC_AND'
                row['acceptCond'].append({'type': SAVE, 'param': [chapter, sorted(sp)[i]],
                                          'param_str': ''})
            out[entry[follow]] = row
    # A step in the middle of a section that lost its condition follows the step before it.
    for q, r in steps.items():
        lost = all(c['param'][0] == 0 for c in conds(r, 'acceptCond'))
        if not lost or q in out:
            continue
        before = [o for o in steps if steps[o]['mainId'] == r['mainId']
                  and steps[o]['order'] < r['order'] and conds(steps[o], 'finishCond')]
        if before:
            top = max(steps[o]['order'] for o in before)
            out[q] = {'acceptCond': [state(o) for o in before if steps[o]['order'] == top],
                      'acceptCondComb': 'LOGIC_AND'}
    return out


def main(pack, table, flows):
    excel = os.path.join(pack, 'ExcelBinOutput')
    old = {r['subId']: r for r in load(table)}
    ours = {r['subId']: r for r in load(os.path.join(excel, 'QuestExcelConfigData.json'))}
    points = load(os.path.join(excel, 'CoopPointExcelConfigData.json'))
    byid = {p['id']: p for p in points}
    flow = {int(os.path.basename(f)[4:-5]): load(f) for f in glob.glob(flows + '/Coop*.json')}
    series = {}
    for f in glob.glob(os.path.join(pack, 'BinOutput/Quest/*.json')):
        j = load(f)
        if j.get('series') in flow:
            series[j['id']] = j['series']
    mains = {}
    for f in glob.glob(os.path.join(pack, 'BinOutput/Quest/*.json')):
        j = load(f)
        if j['id'] in series:
            mains[j['id']] = j
    steps = collections.defaultdict(dict)
    for q, r in ours.items():
        if r['mainId'] in series:
            steps[series[r['mainId']]][q] = r

    accept, hangouts = [], []
    for chapter in sorted(flow):
        saves = {int(k): v for k, v in flow[chapter]['savePointMap'].items()}
        derived = derive(chapter, steps[chapter], mains, saves, points, series)
        for q in sorted(steps[chapter]):
            row = old.get(q)
            if row is None or not conds(row, 'acceptCond'):
                print('no start condition for', q)
                continue
            if any(c['type'] == 'QUEST_COND_UNKNOWN' for c in conds(row, 'acceptCond')):
                row = derived.get(q)
                if row is None:
                    continue
            accept.append({'subId': q, 'acceptCondComb': row.get('acceptCondComb') or 'LOGIC_NONE',
                           'acceptCond': [{'type': c['type'], 'param': c['param'],
                                           'param_str': c.get('param_str', '')}
                                          for c in conds(row, 'acceptCond')]})
        rows = {q: {'acceptCond': conds(r, 'acceptCond'),
                    'acceptCondComb': r.get('acceptCondComb') or 'LOGIC_NONE'}
                for q, r in steps[chapter].items()}
        rows.update({e['subId']: e for e in accept if e['subId'] in steps[chapter]})
        at = {p['acceptQuest']: p['id'] for p in points
              if p['chapterId'] == chapter and p.get('acceptQuest')}
        waits = collections.defaultdict(list)  # save point -> steps it finishes
        for q, r in steps[chapter].items():
            for c in conds(r, 'finishCond'):
                if c['type'] == CONTENT:
                    waits[c['param'][1]].append(q)

        def reached(start):
            """Hangout points nearest before the given steps."""
            seen, out, todo = set(), set(), collections.deque(start)
            while todo:
                q = todo.popleft()
                if q in seen or q not in rows:
                    continue
                seen.add(q)
                if q in at:
                    out.add(at[q])
                    continue
                for c in rows[q]['acceptCond']:
                    if c['type'] == 'QUEST_COND_STATE_EQUAL':
                        todo.append(c['param'][0])
                    elif c['type'] == SAVE:
                        todo.extend(waits[c['param'][1]])
            return out

        ends = [p['id'] for p in points if p['chapterId'] == chapter and p['type'] == 'POINT_END']
        flagged = [s for s, v in saves.items() if v.get('isEnd')]
        started = {c['param'][1] for r in rows.values() for c in r['acceptCond'] if c['type'] == SAVE}
        real = flagged if len(flagged) == len(ends) else \
            [s for s in flagged if waits[s] or s in started]
        choice = {}
        for s in real:
            near = reached(waits[s])
            choice[s] = sorted({e for p in near for e in byid[p].get('postPointList') or []
                                if byid[e]['type'] == 'POINT_END'})
        for s in [s for s in choice if not choice[s]]:
            if len(choice) > len(ends):
                print('   not an ending of the graph:', s)
                del choice[s]
                real.remove(s)
            else:
                choice[s] = list(ends)
        fixed = {}
        while True:
            taken = set(fixed.values())
            hit = False
            for s, c in choice.items():
                left = [e for e in c if e not in taken]
                if s not in fixed and len(c) > 0 and (len(c) == 1 or len(left) == 1):
                    fixed[s] = c[0] if len(c) == 1 else left[0]
                    hit = True
                    break
            if not hit:
                break
        open_ = [s for s in real if s not in fixed]
        rest = [e for e in ends if e not in fixed.values()]
        order = ''
        if open_:  # same order in both lists: ids rise along the story
            order = ' BY ORDER %s -> %s' % (sorted(open_), rest)
            for s, e in zip(sorted(open_), rest):
                fixed[s] = e
        print(chapter, len(real), 'endings of', len(ends), 'missing',
              [e for e in ends if e not in fixed.values()], order)
        hangouts.append({'chapterId': chapter,
                         'confidence': flow[chapter].get('OCELFHBENIB', 5),
                         'endings': {str(s): fixed[s] for s in sorted(fixed)},
                         'failures': sorted(s for s in flagged if s not in fixed)})

        # every step that is in use must be startable
        ok, changed = set(), True
        while changed:
            changed = False
            for q, r in rows.items():
                if q in ok:
                    continue
                res = []
                for c in r['acceptCond']:
                    if c['type'] == 'QUEST_COND_STATE_EQUAL':
                        res.append(c['param'][0] in ok)
                    else:
                        res.append(True)
                if any(res) if 'OR' in r['acceptCondComb'] else all(res):
                    ok.add(q)
                    changed = True
        dead = [q for q in rows if q not in ok]
        unused = [q for q in dead if any(c['param'][0] == NEVER for c in rows[q]['acceptCond'])]
        print('   cannot start', [q for q in dead if q not in unused], 'unused', len(unused),
              'points among them', [q for q in dead if q in at])
    with open(os.path.join(OUT, 'hangout_accept_conditions.json'), 'w', encoding='utf-8') as f:
        f.write('[\n' + ',\n'.join(json.dumps(e) for e in accept) + '\n]\n')
    with open(os.path.join(OUT, 'hangouts.json'), 'w', encoding='utf-8') as f:
        f.write('[\n' + ',\n'.join(json.dumps(e) for e in hangouts) + '\n]\n')
    print(len(accept), 'start conditions,', collections.Counter(
        c['type'] for e in accept for c in e['acceptCond']), collections.Counter(e['acceptCondComb'] for e in accept))


if __name__ == '__main__':
    main(*sys.argv[1:4])
