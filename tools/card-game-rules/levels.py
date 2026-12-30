#!/usr/bin/env python3
"""Reads the special rules of the duels out of their descriptions.

usage: levels.py RESOURCES > RESOURCES/Server/card_game_rules.json

The tables name no rules, only the text shown before a duel does. This turns it into what lies on
the table at the start. Texts it does not understand are listed on stderr.
"""
import json
import re
import sys

root = sys.argv[1]


def table(name):
    with open(f"{root}/ExcelBinOutput/{name}.json", encoding="utf-8") as file:
        return json.load(file)


with open(f"{root}/TextMap/TextMapEN.json", encoding="utf-8") as file:
    texts = json.load(file)


def text(entry, field):
    return re.sub(r"<[^>]*>", "", texts.get(str(entry.get(field)), "")).replace("\\n", "\n")


def key(name):
    return re.sub(r"[^a-z0-9]", "", name.lower())


cards = table("GCGCardExcelConfigData")
supports = {}
talents = {}
for card in cards:
    name = key(text(card, "nameTextMapHash"))
    if card.get("cardType") == "GCG_CARD_ASSIST" and 320000 <= card["id"] < 330000:
        supports.setdefault(name, card["id"])
    if card.get("cardType") == "GCG_CARD_MODIFY" and 200000 <= card["id"] < 300000:
        talents.setdefault(name, card["id"])
related = {card["id"]: card.get("relatedCharacterId", 0) for card in table("GCGDeckCardExcelConfigData")}
characters = {c["id"]: key(text(c, "nameTextMapHash")) for c in table("GCGCharExcelConfigData")}
decks = {deck["id"]: deck for deck in table("GCGDeckExcelConfigData")}
games = {game["id"]: game for game in table("GCGGameExcelConfigData")}

# The cards of the game for its rules; they lie on the opponent's side.
BOTH = {"Hydro": 421001, "Pyro": 421008, "Electro": 421009, "Cryo": 421006, "Dendro": 421007}
OPPONENT = [
    (r"the opposing active character will be affected by Hydro", 421003),
    (r"[Ss]witch to the next character", 421005),
    (r"first player to declare the end of their Round", 421012),
    (r"opponent triggers an Elemental Reaction,? ?:? ?[Aa]ll opposing characters will be healed for 2 HP", 422010),
    (r"it can restore its broken Elemental Ward", 422006),
    (r"for each opposing character defeated this Round, the remaining", 422005),
    (r"Mutation Stone: Your opponent's active character deals \+2 DMG", 422002),
    (r"Once (?:all )?4 Candle of Life points", 422007),
    (r"Once (?:all )?5 Candle of Life points", 422008),
    (r"Opposing characters deal \+1 DMG", 422053),
    (r"After you play an Action Card: The opponent's active character gains 2 Shield points", 422049),
    (r"Geo Samachurl\" takes the field, \"Mutation Stone", 422011),
    (r"All of your characters are affected by 2 instances of Cryo", 422071),
    (r"fail to see through a Whopperflower's disguise", 422062),
]
# The same for the player's side.
OWN = [
    (r"After an opposing character is defeated, you create 1 Omni Die and draw 1 card", 423007),
    (r"Frontline Fulcrum", 423005),
    (r"first Action Card you use per round will cost 2 fewer", 423008),
    (r"\+2 DMG when executing a Plunging Attack", 423009),
    (r"The Elements Entwined", 422012),
    (r"characters who have no more than 6 HP deal \+2 DMG", 423011),
    (r"Extended Explosion", 423012),
]
MUTATION_STONE = 402002
OWN_STATUS = [
    (r"first time each of your characters uses a Skill or equips a Talent per Round, spend 1 fewer", 403002),
    (r"first Skill or first Talent every one of your characters uses or equips each Round will cost 1 fewer", 403002),
]


def support(name):
    """The number of a support card; some texts shorten the name."""
    wanted = key(name)
    return supports.get(wanted) or next(
        (card for full, card in supports.items() if full.startswith(wanted)), None)


def rules(level, rule):
    own, other = {}, {}
    rest = rule
    enemy = decks.get(games[level].get("enemyCardGroupId"), {}).get("characterList", [])

    def found(pattern):
        nonlocal rest
        match = re.search(pattern, rest)
        if match:
            rest = rest[: match.start()] + rest[match.end():]
        return match

    while match := found(r"Your Support Zone starts with 1 \"([^\"]+)\" card\.?"):
        own.setdefault("support", []).append(support(match[1]))
    while match := found(r"Start with 1 \"([^\"]+)\" (?:card )?on the opponent's side of the field\.?"):
        if support(match[1]):
            other.setdefault("support", []).append(support(match[1]))
        else:
            print(level, "no support card", match[1], file=sys.stderr)
    if match := found(r"When Action Phase begins, the active characters on both sides will be affected by (\w+)\.?"):
        other.setdefault("support", []).append(BOTH[match[1]])
    for pattern, card in OPPONENT:
        if found(pattern):
            other.setdefault("support", []).append(card)
    for pattern, card in OWN:
        if found(pattern):
            own.setdefault("support", []).append(card)
    if 422011 in other.get("support", []):
        other["equip"] = [[who, MUTATION_STONE] for who in enemy if characters.get(who) == "geosamachurl"]
    for pattern, card in OWN_STATUS:
        if found(pattern):
            own.setdefault("status", []).append(card)
    if match := found(r"[Ww]hen the battle begins, all your characters will gain (\d) Energy\.?"):
        own["energy"] = int(match[1])
    if match := found(r"(?:When|After) the battle begins, all characters (?:on|from) both sides gain (\d) Energy\.?"):
        own["energy"] = other["energy"] = int(match[1])
    if match := found(r"When the battle begins, all opposing characters gain (\d) Energy\.?"):
        other["energy"] = int(match[1])
    if match := found(r"When every Action Phase begins, all your characters gain (\d) Energy\.?"):
        own.setdefault("support", []).append(422033)
    # The opponents are often variants with a number of their own, but with the same name and skills.
    for match in re.finditer(r"\"([^\"]+?)[,.]?\"", rule):
        name = key(match[1])
        card = talents.get(name)
        if card and "Talent Card" in rule:
            wanted = characters.get(related.get(card))
            who = next((c for c in enemy if characters.get(c) == wanted), None)
            if who:
                other.setdefault("equip", []).append([who, card])
            else:
                print(level, "nobody for the talent card", match[1], file=sys.stderr)
        elif name == "hilichurlreserve":
            other.setdefault("support", []).append(422070)
    if match := found(r"\"([^\"]+)\" starts with (\d) Energy\.?"):
        other["charged"] = [[who, int(match[2])] for who in enemy if characters.get(who) == key(match[1])]
    if "is immune to Frozen, Stun" in rule or "gains immunity to Frozen, Stun" in rule:
        named = [who for who in enemy if characters.get(who) and characters[who] in key(rule)]
        if named:
            other["immune"] = named
        else:
            print(level, "nobody is immune:", rule[:200], file=sys.stderr)
    result = {"game": level}
    if own:
        result["own"] = own
    if other:
        result["other"] = other
    return result


levels = {row["levelId"] for row in table("GCGWorldLevelExcelConfigData")}
for row in table("GCGBossLevelExcelConfigData"):
    levels |= {row["normalLevelId"], row["hardLevelId"]}
result, missing = [], []
for row in sorted(table("GCGGameRewardExcelConfigData"), key=lambda row: row["levelId"]):
    level = row["levelId"]
    if level not in levels:
        continue
    match = re.search(r"Special Rule.*", text(row, "levelDecTextMapHash"), re.S)
    if not match:
        continue
    rule = match[0].split("\nHint")[0]
    entry = rules(level, rule)
    if len(entry) > 1:
        result.append(entry)
    elif not games[level].get("cardGroupId"):
        missing.append((level, rule))
print("[\n" + ",\n".join(json.dumps(entry) for entry in result) + "\n]")
print(len(result), "duels with rules;", len(missing), "not understood:", file=sys.stderr)
for level, rule in missing:
    print(level, rule[:300], file=sys.stderr)
