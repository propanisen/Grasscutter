// The characters only opponents play with. opponents.py takes their numbers from the game data;
// skills that do more than plain damage are written here after the text on the card.
import { $, Aura, DamageType, DiceType, Reaction, originalDiceCostOfCard } from "@gi-tcg/core/data";
import { createBinding, createDefine } from "@gi-tcg/core/gts/runtime";
import vm from "@gi-tcg/core/gts/vm";
// The registry has to be open: this file is loaded before the rest of the cards.
import "card-registry";
import characters from "./opponents.json";

/** Something with a name, values and parts, the way the rules want it. */
const part = (name, values = [], ...parts) => ({
  name,
  positionals: () => values,
  named: parts.length ? { attributes: parts } : null,
});
const act = (action) => part("~action", [action]);
const on = (event, ...parts) => part("on", [event], ...parts);
const when = (check) => part("when", [check]);

function define(kind, id, ...parts) {
  const number = { ...part("id", [id]), binding: "public" };
  const card = part(kind, [], number, ...parts);
  createDefine(vm, card);
  return createBinding(vm, card)[0];
}

const status = (id, ...parts) => define("status", id, ...parts);

/** A passive skill that does something once, when the character enters the game. */
let starts = 0;
const atStart = (action) => [
  // Each has its own name: a character can have several.
  on("selfActivated", part("usage", [1], part("name", [`activatedUsage${++starts}`])), act(action)),
];

/** Physical damage becomes damage of this element. */
const infusion = (element) =>
  on("modifySkillDamageType", when((c) => c.e.type === DamageType.Physical),
    act((c) => c.e.changeDamageType(element)));

// --- building blocks -----------------------------------------------------------------------

const summon = (id, ...parts) => define("summon", id, ...parts);
const combatStatus = (id, ...parts) => define("combatStatus", id, ...parts);
const team = part("listenTo", ["samePlayer"]);
const everybody = part("listenTo", ["all"]);
const usage = (count, ...parts) => part("usage", [count], ...parts);
const byHand = part("autoDecrease", [false]);
const once = (name) => usage(1, part("name", [name]));
const oncePerRound = (name) => part("usage", ["perRound", 1], part("name", [name]));
const master = (c) => c.self.master;
const { Physical, Cryo, Hydro, Pyro, Electro, Anemo, Geo, Dendro, Piercing } = DamageType;
const oppStandby = $.opp.standby;

/** Takes less damage every time. */
const takesLess = (value, ...parts) => on("decreaseDamaged", ...parts, act((c) => c.e.decreaseDamage(value)));
const immune = () => on("decreaseDamaged", act((c) => c.e.decreaseDamage(c.e.value)));
const dealsMore = (value, check = () => true) =>
  on("increaseSkillDamage", when(check), act((c) => c.e.increaseDamage(value)));
const takesMore = (element, value, check = () => true) =>
  on("increaseDamaged", when((c) => c.e.type === element && check(c)), act((c) => c.e.increaseDamage(value)));
const halves = (element) =>
  on("multiplyDamaged", when((c) => c.e.type === element), act((c) => c.e.divideDamage(2)));
const neverFrozen = () =>
  on("modifyReaction", when((c) => c.e.type === Reaction.Frozen), act((c) => c.e.cancelCoreEffects()));

/** Survives one defeat with this much health. */
const rebirth = (id, health) => status(id, on("beforeDefeated", act((c) => {
  c.immune(health);
  c.dispose();
})));

/** No skills until the round ends. */
const stunned = (id) => status(id, part("oneDuration"), part("tags", ["disableSkill"]));
const stun = stunned(100001);

/** No skills, and 6 damage when the round ends. */
const burntOut = (id) => status(id, part("tags", ["disableSkill"]), on("endPhase", act((c) => {
  c.damage(Piercing, 6, master(c));
  c.dispose();
})));

/**
 * Something made of an element: the character carries the element, every reaction with it uses up
 * one of two applications, and after the second one it breaks.
 */
const elemental = (id, element, broken, ...parts) => status(id,
  usage(2),
  on("selfEnter", act((c) => {
    c.cleanAura("all", master(c));
    c.apply(element, master(c));
  })),
  on("reaction", when((c) => c.e.relatedTo(element)), act((c) => {
    if (c.getVariable("usage") > 1) {
      c.consumeUsage();
      c.apply(element, master(c));
    } else {
      if (broken) c.characterStatus(broken, master(c));
      c.dispose();
    }
  })),
  ...parts);
const ward = (id, element, broken = stun, ...parts) => elemental(id, element, broken, immune(), ...parts);

/** The character always carries its element and takes no damage from it. */
const lifeform = (id, element, aura, ...parts) => status(id,
  on("selfEnter", act((c) => {
    c.cleanAura("all", master(c));
    c.apply(element, master(c));
  })),
  on("modifyReaction", when((c) => master(c).aura === aura), act((c) => c.e.cancelApplyAura())),
  on("decreaseDamaged", when((c) => c.e.type === element), act((c) => c.e.decreaseDamage(c.e.value))),
  ...parts);

/** A shield that wears off: geo damage uses it up twice as fast. */
const stoneShield = (id, value, kind = status, ...parts) => kind(id, part("tags", ["barrier"]),
  on("decreaseDamaged", usage(3, byHand), act((c) => {
    c.e.decreaseDamage(value);
    c.consumeUsage(c.e.type === Geo ? Math.min(2, c.getVariable("usage")) : 1);
  })), ...parts);

/** The next action is this skill. With "next", another prepared skill follows. */
const prepares = (id, skill, next) =>
  status(id, part("prepare", [skill], ...(next ? [part("nextStatus", [next])] : [])));

/** Skills that take two turns: the first one only passes. */
const twoTurns = (first, pause, second, skill) => prepares(first, pause, prepares(second, skill));

const infusions = (id, element) => status(id,
  on("modifySkillDamageType", when((c) => c.e.type === Physical), usage(3),
    act((c) => c.e.changeDamageType(element))));

/** Hits whoever comes in on this side. */
const trap = (id, element, value) => combatStatus(id,
  on("switchActive", usage(2), act((c) => c.damage(element, value, $.my.active))));

/** Two hits of its element: afterwards it deals and takes more of it. */
const devourer = (id, element) => {
  const full = (c) => c.getVariable("level") >= 2;
  return status(id, part("variable", ["level", 0], part("range", [2])),
    on("damaged", when((c) => c.e.types.includes(element) && !full(c)), act((c) => c.addVariable("level", 1))),
    dealsMore(1, (c) => c.e.type === element && full(c)),
    takesMore(element, 2, full));
};

/** The spirit wakes up: more damage in its element for two rounds, but also more taken. */
const awakening = (id, element) => status(id, part("duration", [2]), infusion(element),
  dealsMore(1), takesMore(element, 2));

const alertMek = (id, element, against) => combatStatus(id,
  part("variable", ["cards", 0]),
  on("playCard", part("listenTo", ["all"]), when((c) => c.e.who !== c.self.who), act((c) => {
    c.addVariable("cards", 1);
    if (c.getVariable("cards") < 3) return;
    c.setVariable("cards", 0);
    c.damage(element, 1);
  })),
  on("damaged", when((c) => isArkhe(c, against)), act((c) => c.dispose())));

// The rules name the two sides of Arkhe the other way round, and so do the tags in the game data:
// "ousia" is what the cards call Pneuma.
const PNEUMA = "ousia";
const OUSIA = "pneuma";
const isArkhe = (c, side) =>
  c.e.firstSource.definition.type === "character" && c.e.firstSource.definition.tags.includes(side);

// --- statuses and summons ------------------------------------------------------------------

const flowfireEdge = infusions(133021, Pyro);
const rippleEdge = infusions(134031, Electro);
const pyroTalisman = infusions(133031, Pyro);
const electroTalisman = infusions(134011, Electro);

const healingRain = summon(132021, part("hint", [DamageType.Heal, 1]),
  on("endPhase", usage(2), act((c) => {
    c.damage(DamageType.Heal, 1, $.my.active);
    c.apply(Hydro, $.my.active);
    c.apply(Hydro, $.opp.active);
  })));
const everyRound = (id, element, value, times) => summon(id, part("hint", [element, value]),
  on("endPhase", usage(times), act((c) => c.damage(element, value))));
const tanglebolt = everyRound(134041, Electro, 2, 2);
const whirlwind = everyRound(135011, Anemo, 1, 2);
const munitions = summon(137041, part("hint", [Dendro, 2]), on("endPhase", usage(1), act((c) => {
  c.damage(Piercing, 1, oppStandby);
  c.damage(Dendro, 2);
})));
const stoneDrake = summon(136051, part("hint", [Geo, 1]),
  on("endPhase", usage(3), act((c) => c.damage(Geo, 1))),
  on("decreaseDamaged",
    when((c) => [3606].includes(c.e.target.definition.id)), part("usage", ["perRound", 1]), act((c) => {
      c.e.decreaseDamage(2);
      c.consumeUsage(c.e.type === Geo ? Math.min(2, c.getVariable("usage")) : 1);
    })));

const missile = trap(130041, Physical, 2);
const vines = trap(137031, Dendro, 1);
const thundercall = combatStatus(134101,
  on("declareEnd", usage(2), act((c) => c.damage(Electro, 1, $.my.active))));
const pedestal = combatStatus(136031, takesLess(1, usage(2),
  when((c) => c.e.target.isActive() && c.e.target.definition.tags.includes("hilichurl"))));
const corrosion = combatStatus(136021, on("endPhase",
  usage(1, part("append", [3])),
  act((c) => {
    for (const ch of c.queryAll($.my.character)) {
      if (ch.isActive() || ch.health > 3) c.damage(Piercing, 1, ch);
    }
  })));
const alertOusia = alertMek(132081, Cryo, PNEUMA);
const alertPneuma = alertMek(134111, Hydro, OUSIA);

const hoarfrostShield = elemental(131011, Cryo, null, takesLess(2));
const woodenShield = elemental(137021, Dendro, null, takesLess(2));
const cragShield = stoneShield(136011, 2);
const cryoWard = ward(131031, Cryo, stun, neverFrozen());
const hydroWard = ward(132012, Hydro);
const pyroWard = ward(133011, Pyro);
const electroWard = ward(134042, Electro);
const surgingWard = ward(122035, Hydro, burntOut(122036));
const flameWard = ward(123023, Pyro, burntOut(123025));
const thunderWard = ward(124063, Electro, burntOut(124064));
const cryoGear = elemental(131041, Cryo, stun, takesLess(1), dealsMore(1));
const hydroGear = elemental(132031, Hydro, stun, takesLess(1));
const pyroGear = elemental(133061, Pyro, stun, takesLess(1), dealsMore(1));
const electroGear = elemental(134071, Electro, stun, takesLess(1), dealsMore(1));
const geoGear = stoneShield(136041, 1);
const crystalWard = combatStatus(136042, part("tags", ["barrier"]),
  on("decreaseDamaged", when((c) => c.e.target.isActive()), usage(3), act((c) => c.e.decreaseDamage(1))),
  on("entityDispose", when((c) => c.e.entity.definition.id === geoGear), act((c) => c.dispose())));

const cryoLife = lifeform(131071, Cryo, Aura.Cryo, neverFrozen());
const hydroLife = lifeform(132041, Hydro, Aura.Hydro);
const electroLife = lifeform(134061, Electro, Aura.Electro);

const cryoSpirit = awakening(131061, Cryo);
const hydroSpirit = awakening(132061, Hydro);
const electroSpirit = awakening(134121, Electro);
const electroDevourer = devourer(134091, Electro);
const geoDevourer = devourer(136022, Geo);

const aerial = status(137011, takesLess(1));
const terrain = status(132051, dealsMore(1));
const scorched = status(137012);
const activated = status(137013,
  on("endPhase", act((c) => c.gainEnergy(1, master(c)))),
  on("selfDispose", when((c) => c.isSelfDisposeCausedByDefeatedHeuristically()),
    act((c) => c.gainEnergy(1, $.opp.active))));

/** What a ruin drake absorbed: 130051 for Cryo up to 130057 for Dendro. */
const ABSORBED = [Cryo, Hydro, Pyro, Electro, Anemo, Geo, Dendro]
  .map((element, i) => ({ element, status: status(130051 + i, halves(element)) }));
const absorbedBy = (character) => ABSORBED.find((a) => character.hasStatus(a.status));

const ousiaBoost = status(130091, part("oneDuration"));
const pneumaBoost = status(130101, part("oneDuration"));
const mistBubble = status(132011, part("tags", ["disableSkill"]), on("endPhase", act((c) => {
  c.damage(Hydro, 1, master(c));
  c.dispose();
})));
const gurglingBubble = stunned(132071);
const taintedWaters = status(132091, neverFrozen(),
  dealsMore(2, (c) => master(c).health <= 5),
  on("useSkill", when((c) => master(c).health >= 6), act((c) => c.damage(Piercing, 1, oppStandby))));

const frenzy = (id, talisman) => status(id,
  on("actionPhase", when((c) => master(c).isActive()), act((c) => {
    c.heal(3, master(c));
    c.characterStatus(talisman, master(c));
    c.dispose();
  })));
const pyroFrenzy = frenzy(133032, pyroTalisman);
const electroFrenzy = frenzy(134012, electroTalisman);

const cryoCore = rebirth(121035, 6);
const bigCryoCore = rebirth(121036, 10);
const electroCore = rebirth(124015, 6);
const bigElectroCore = rebirth(124016, 10);
const sealedWitch = (id, health) => status(id,
  on("actionPhase", when((c) => master(c).health <= health), act((c) => c.dispose())),
  on("beforeDefeated", act((c) => {
    c.immune(1);
    c.dispose();
  })));
const smallWitch = sealedWitch(121023, 15);
const bigWitch = sealedWitch(121024, 25);

const pearl = status(124033, part("tags", ["barrier"]),
  on("decreaseDamaged", usage(2, byHand), act((c) => {
    c.e.decreaseDamage(1);
    if (c.e.source.definition.type !== "summon") c.consumeUsage();
  })),
  dealsMore(1));

// What a skill gets ready. The numbers in front are the cards that say so.
const iai = twoTurns(130031, 30035, 130032, 30034);
const whirling = prepares(130042, 30045, prepares(130043, 30046));
const chargedAttack = twoTurns(131062, 31066, 131063, 31065);
const lashes = prepares(132062, 32065, prepares(132063, 32066));
const pyroIai = twoTurns(133033, 33037, 133034, 33036);
const electroIai = twoTurns(134013, 34017, 134014, 34016);
const truncheon = prepares(133071, 33075);
const combinedFire = prepares(133081, 33085, prepares(133082, 33086));
const shieldBlock = status(134081, part("shield", [2]), part("prepare", [34085]));
const SWIRLED = [Cryo, Hydro, Pyro, Electro];
const stormwind = status(135021, part("shield", [2]), part("variable", ["element", 0], part("visible", [false])),
  part("prepare", [35025]),
  on("damaged", when((c) => SWIRLED.some((e) => c.e.types.includes(e))), act((c) => {
    // The skill comes after this status is gone, so the character keeps the element.
    master(c).variables.stormElement = SWIRLED.find((e) => c.e.types.includes(e));
  })));

// --- skills --------------------------------------------------------------------------------

const switchAfterSkill = () => [on("useSkill", act((c) => c.switchActive($.my.next)))];
const startsWith = (what) => atStart((c) => c.characterStatus(what));
const startsWithEnergy = () => atStart((c) => c.gainEnergy(2, c.self));
const hits = (element, value, then) => (c) => {
  c.damage(element, value);
  then(c);
};
const gains = (what) => (c) => c.characterStatus(what);
const givesTarget = (what) => (c) => c.characterStatus(what, $.opp.active);
const laysOut = (what) => (c) => c.combatStatus(what, "opp");
const sweeps = (standby, element, value, then = () => {}) => (c) => {
  c.damage(Piercing, standby, oppStandby);
  c.damage(element, value);
  then(c);
};

/** Fire and lightning change how a mushroom fights, once and for all. */
const mushroom = (state) => [
  ...startsWith(state),
  on("damaged", when((c) => (c.e.types.includes(Pyro) || c.e.types.includes(Electro)) && c.self.hasStatus(state)), act((c) => {
    c.dispose(c.self.hasStatus(state));
    c.characterStatus(c.e.types.includes(Pyro) ? scorched : activated);
  })),
];
const wakesUp = (spirit) => [on("damaged", when((c) => c.self.health <= 7), once("awakened"), act((c) => {
  c.gainEnergy(1, c.self);
  c.characterStatus(spirit);
}))];
const shutsDown = (against) => [on("damaged", when((c) => isArkhe(c, against)), act((c) => c.characterStatus(stun)))];
const mourns = (what) => [on("defeated", team,
  when((c) => c.e.target.id !== c.self.id && [3303, 3401].includes(c.e.target.definition.id)),
  act((c) => c.characterStatus(what)))];
const restores = (what) => [on("useSkill", when((c) => !c.self.hasStatus(what)), act((c) => c.characterStatus(what)))];
/** The core grows again when a round starts, this many times in a game. */
const regrows = (core, times) => [
  ...startsWith(core),
  on("actionPhase", when((c) => !c.self.hasStatus(core)), usage(times, part("name", ["regrown"])),
    act((c) => c.characterStatus(core))),
];
const wardAfter = (reborn, what) => [
  on("entityDispose", when((c) => c.e.entity.definition.id === reborn && c.self.variables.alive),
    act((c) => c.characterStatus(what)))];
const becomesWitch = (seal) => [
  ...startsWith(seal),
  on("entityDispose", when((c) => c.e.entity.definition.id === seal), act((c) => c.transformDefinition(c.self, 6301))),
];
const wait = () => {};

/** What a whopperflower pretends to be: these look like real cards, but with wrong values. */
const DISGUISES = Array.from({ length: 15 }, (_, i) => 133085 + i);
for (const id of DISGUISES) define("eventCard", id, part("undiscoverable"), act(wait));

/** What a skill does: a function for skills to use, a list of parts for passive ones. */
const SPECIAL = {
  21026: becomesWitch(smallWitch),
  21027: becomesWitch(bigWitch),
  21037: regrows(cryoCore, 1),
  21038: regrows(bigCryoCore, 1),
  22036: wardAfter(122031, surgingWard),
  22056: hits(Hydro, 4, (c) => c.equip(122051)),
  23025: wardAfter(123022, flameWard),
  23038: (c) => {
    c.damage(Pyro, 3);
    oncePerGame(c, () => c.equip(123031));
  },
  23048: (c) => preparesBlast(c, 3),
  23049: (c) => preparesBlast(c, 6),
  23055: [on("damaged", when((c) => c.self.health <= 6), once("roared"), act((c) => {
    c.abortPreview();
    for (const player of [c.player, c.oppPlayer]) {
      for (const card of player.pile.slice(0, 9).toReversed()) c.discard(card);
    }
  }))],
  23065: [on("actionPhase", act((c) => {
    c.characterStatus(123061);
    const cards = c.allCardDefinitions((card) => ["eventCard", "support", "equipment"].includes(card.type)
      && originalDiceCostOfCard(card) === 2);
    if (cards.length) c.createHandCard(c.random(cards).id);
  }))],
  24017: regrows(electroCore, 2),
  24018: regrows(bigElectroCore, 2),
  24035: startsWith(pearl),
  24036: hits(Electro, 1, (c) => {
    c.characterStatus(pearl);
    c.summon(124031);
  }),
  24038: (c) => {
    c.damage(Electro, 3);
    const left = c.self.hasStatus(pearl);
    if (left && c.countOfSkill() === 0) left.addVariable("usage", 1);
  },
  24068: [...startsWith(124061), ...wardAfter(124061, thunderWard)],
  27035: (c) => {
    c.damage(Dendro, 4);
    oncePerGame(c, () => c.equip(127032));
  },
  30023: switchAfterSkill(),
  30033: gains(iai),
  30035: wait,
  30036: [on("endPhase", when((c) => c.self.isActive()), act((c) => c.gainEnergy(1, c.self)))],
  30042: hits(Physical, 1, gains(whirling)),
  30043: hits(Physical, 4, laysOut(missile)),
  30044: [halves(Physical)],
  30045: hits(Physical, 1, wait),
  30046: hits(Physical, 1, (c) => c.gainEnergy(1, c.self)),
  30053: (c) => {
    const absorbed = absorbedBy(c.self);
    c.damage(absorbed?.element ?? Physical, absorbed ? 6 : 5);
    if (absorbed) c.dispose(c.self.hasStatus(absorbed.status));
  },
  30054: [halves(Physical)],
  30055: [on("damaged", when((c) => !absorbedBy(c.self) && ABSORBED.some((a) => c.e.types.includes(a.element))),
    act((c) => c.characterStatus(ABSORBED.find((a) => c.e.types.includes(a.element)).status)))],
  30092: hits(Physical, 2, gains(ousiaBoost)),
  30093: hits(Physical, 3, gains(ousiaBoost)),
  30094: [on("increaseSkillDamage", team, act((c) => c.e.increaseDamage(c.self.hasStatus(ousiaBoost) ? 2 : 1)))],
  30095: shutsDown(PNEUMA),
  30102: hits(Physical, 2, gains(pneumaBoost)),
  30103: hits(Physical, 3, gains(pneumaBoost)),
  30104: [on("useSkill", team, act((c) => c.heal(c.self.hasStatus(pneumaBoost) ? 2 : 1, $.macros.myMostInjured)))],
  30105: shutsDown(OUSIA),
  31014: startsWith(hoarfrostShield),
  31023: switchAfterSkill(),
  31034: startsWith(cryoWard),
  31043: hits(Cryo, 3, gains(cryoGear)),
  31044: startsWithEnergy(),
  31054: mushroom(aerial),
  31063: gains(chargedAttack),
  31064: wakesUp(cryoSpirit),
  31066: wait,
  31073: startsWith(cryoLife),
  32012: hits(Hydro, 1, givesTarget(mistBubble)),
  32013: hits(Hydro, 4, givesTarget(mistBubble)),
  32014: startsWith(hydroWard),
  32016: restores(hydroWard),
  32022: hits(Hydro, 1, (c) => c.summon(healingRain)),
  32032: hits(Hydro, 2, (c) => c.heal(c.self.hasStatus(hydroGear) ? 2 : 1, $.my.standby.limit(2))),
  32033: hits(Hydro, 3, gains(hydroGear)),
  32034: startsWithEnergy(),
  32043: startsWith(hydroLife),
  32054: mushroom(terrain),
  32063: gains(lashes),
  32064: wakesUp(hydroSpirit),
  32065: hits(Physical, 2, wait),
  32072: hits(Hydro, 2, givesTarget(gurglingBubble)),
  32084: atStart((c) => c.combatStatus(alertOusia)),
  32085: shutsDown(PNEUMA),
  32094: startsWith(hydroLife),
  32095: startsWith(taintedWaters),
  33013: hits(Pyro, 7, wait),
  33014: startsWith(pyroWard),
  33016: restores(pyroWard),
  33024: startsWith(flowfireEdge),
  33033: gains(pyroIai),
  33034: startsWith(pyroTalisman),
  33035: mourns(pyroFrenzy),
  33037: wait,
  33052: hits(Pyro, 3, (c) => c.switchActive($.my.next)),
  33063: hits(Pyro, 3, gains(pyroGear)),
  33064: startsWithEnergy(),
  33072: hits(Pyro, 1, gains(truncheon)),
  33074: shutsDown(OUSIA),
  33094: [part("variable", ["asks", 0], part("visible", [false])), part("variable", ["fooled", 0], part("visible", [false])),
    on("actionPhase", act((c) => {
      const cards = c.state.data.entities;
      const real = c.randomSubset(c.allCardDefinitions((card) => ["eventCard", "support", "equipment"].includes(card.type)), 2);
      c.self.variables.asks = 1;
      c.emitEvent("requestSelectCard", c.skillInfo, 1 - c.self.who,
        { type: "createHandCard", cards: c.shuffle([...real, cards.get(c.random(DISGUISES))]) });
    })),
    on("handCardInserted", everybody,
      when((c) => c.self.variables.asks && c.e.who !== c.self.who && DISGUISES.includes(c.e.entity.definition.id)),
      act((c) => {
        c.self.variables.fooled = 1;
        c.gainEnergy(1, c.self);
      })),
    // Nothing says that the disguise stays in the hand, and it has no effect of its own.
    on("selectCard", everybody, when((c) => c.self.variables.asks && c.e.who !== c.self.who), act((c) => {
      c.self.variables.asks = 0;
      if (c.self.variables.fooled) for (const card of c.oppPlayer.hands) if (DISGUISES.includes(card.definition.id)) c.dispose(card);
    }))],
  33082: sweeps(1, Pyro, 1),
  33083: hits(Pyro, 2, gains(combinedFire)),
  33084: shutsDown(PNEUMA),
  33085: hits(Pyro, 2, wait),
  34013: gains(electroIai),
  34014: startsWith(electroTalisman),
  34015: mourns(electroFrenzy),
  34017: wait,
  34023: switchAfterSkill(),
  34034: startsWith(rippleEdge),
  34042: (c) => c.summon(tanglebolt),
  34043: hits(Electro, 4, (c) => c.summon(tanglebolt)),
  34044: startsWith(electroWard),
  34063: startsWith(electroLife),
  34073: hits(Electro, 3, gains(electroGear)),
  34074: startsWithEnergy(),
  34082: gains(shieldBlock),
  34083: sweeps(2, Electro, 2),
  34084: shutsDown(PNEUMA),
  34085: hits(Electro, 3, wait),
  34091: hits(Electro, 1, laysOut(corrosion)),
  34092: hits(Electro, 2, laysOut(corrosion)),
  34093: hits(Electro, 6, laysOut(corrosion)),
  34094: startsWith(electroDevourer),
  34102: hits(Electro, 2, laysOut(thundercall)),
  34114: atStart((c) => c.combatStatus(alertPneuma)),
  34115: shutsDown(OUSIA),
  34124: wakesUp(electroSpirit),
  35012: hits(Anemo, 2, (c) => c.summon(whirlwind)),
  35022: gains(stormwind),
  35023: hits(Anemo, 3, (c) => {
    for (const ch of c.queryAll($.my.character.tag("fatui"))) if (ch.id !== c.self.id) c.gainEnergy(1, ch);
  }),
  35024: [part("variable", ["stormElement", 0], part("visible", [false]))],
  35025: (c) => {
    const element = c.self.variables.stormElement;
    c.damage(element || Physical, element ? 3 : 2);
    c.self.variables.stormElement = 0;
  },
  36014: startsWith(cragShield),
  36021: hits(Geo, 1, laysOut(corrosion)),
  36022: hits(Geo, 2, laysOut(corrosion)),
  36023: hits(Geo, 6, laysOut(corrosion)),
  36024: startsWith(geoDevourer),
  36032: hits(Geo, 2, (c) => c.combatStatus(pedestal)),
  36043: hits(Geo, 3, (c) => {
    c.characterStatus(geoGear);
    c.combatStatus(crystalWard);
  }),
  36044: startsWithEnergy(),
  36054: mushroom(terrain),
  36063: hits(Geo, 3, (c) => c.summon(stoneDrake)),
  36064: [on("damaged", when((c) => c.self.health <= 7), oncePerRound("charged"), act((c) => c.gainEnergy(1, c.self)))],
  37014: mushroom(aerial),
  37024: startsWith(woodenShield),
  37032: hits(Dendro, 1, laysOut(vines)),
  37043: hits(Dendro, 2, (c) => c.summon(munitions)),
  37044: shutsDown(OUSIA),
};

/** Entries the game keeps for itself: they only say what another skill already does. */
const SILENT = new Set([23026, 24066, 24067, 30056, 31015, 31035, 31045, 32015, 32035, 33015, 33065,
  34045, 34075, 36065, 37025]);

/** Skills nobody can choose: another skill gets them ready. */
const PREPARED = new Set([30034, 30035, 30045, 30046, 31065, 31066, 32065, 32066, 33036, 33037, 33075,
  33085, 33086, 34016, 34017, 34085, 35025]);

function preparesBlast(c, shield) {
  c.characterStatus(123041, c.self, { overrideVariables: { shield } });
  c.characterStatus(123043);
}

/** Skills with a part that works once in a game: their characters remember it. */
const ONCE = new Set([23038, 27035]);
const memory = define("skill", 9000001, part("skillType", ["passive"],
  part("variable", ["didOnce", 0], part("visible", [false]))));

function oncePerGame(c, action) {
  if (c.self.variables.didOnce) return;
  c.self.variables.didOnce = 1;
  action();
}

const defined = new Set();

function defineSkill({ id, known, kind, cost, damage }) {
  if (known || SILENT.has(id) || defined.has(id)) return;
  const special = SPECIAL[id];
  if (Array.isArray(special)) {
    define("skill", id, part("skillType", ["passive"], ...special));
  } else {
    define("skill", id, part("skillType", [kind]), ...(PREPARED.has(id) ? [part("prepared")] : []),
      ...cost.map(([type, count]) => part("cost", [DiceType[type === "Same" ? "Aligned" : type], count])),
      act(special ?? ((c) => c.damage(DamageType[damage[0]], damage[1]))));
  }
  defined.add(id);
}

for (const { id, health, energy, tags, skills } of characters) {
  // A character with a skill nobody wrote yet stays out: the server then refuses the game.
  if (skills.some((skill) => !skill.known && !skill.damage && !SPECIAL[skill.id] && !SILENT.has(skill.id))) continue;
  skills.forEach(defineSkill);
  define("character", id, part("since", ["v3.3.0"]), part("tags", tags), part("health", [health]),
    part("energy", [energy]), part("skills", [
      ...skills.map((skill) => skill.id), ...(skills.some((skill) => ONCE.has(skill.id)) ? [memory] : [])]));
}

// --- the special rules of duels --------------------------------------------------------------
// Cards that lie on the table from the start, see levels.py. "own" is the side they lie on.

// They are no cards to be drawn when a rule asks for a random one.
const support = (id, ...parts) => define("support", id, part("undiscoverable"), ...parts);
const each = (id, action) => support(id, on("actionPhase", act(action)));

/** The active characters of both sides get wet, burn and so on. */
const weather = (id, element) => each(id, (c) => {
  c.apply(element, $.my.active);
  c.apply(element, $.opp.active);
});
weather(421001, Hydro);
weather(421006, Cryo);
weather(421007, Dendro);
weather(421008, Pyro);
weather(421009, Electro);
each(421003, (c) => c.apply(Hydro, $.my.active));
each(422033, (c) => c.gainEnergy(1, $.my.character));

support(421005, on("useSkill", team, oncePerRound("blown"), act((c) => c.switchActive($.my.next))));
support(421012, on("declareEnd", everybody, oncePerRound("punished"),
  act((c) => c.damage(Piercing, 1, c.e.who === c.self.who ? $.my.character : $.opp.character))));

support(422002,
  on("increaseSkillDamage", team, when((c) => c.e.source.isActive()), act((c) => c.e.increaseDamage(2))),
  on("defeated", team, usage(2), act(() => {})));

const lastingShield = status(402001, part("shield", [2, 4]));
const fury = status(403008, part("variable", ["layer", 1], part("append", [2])),
  on("increaseSkillDamage", act((c) => c.e.increaseDamage(c.getVariable("layer")))));
support(422005, part("variable", ["down", 0], part("visible", [false])),
  on("defeated", team, act((c) => c.addVariable("down", 1))),
  on("endPhase", act((c) => {
    for (let i = c.getVariable("down"); i > 0; i--) {
      c.characterStatus(lastingShield, $.my.character);
      c.characterStatus(fury, $.my.character);
    }
    c.setVariable("down", 0);
  })));

/** The abyss mages and what surrounds them: the skill that starts it, and the ward. */
const WARDS = new Map([[31034, cryoWard], [32014, hydroWard], [33014, pyroWard], [34044, electroWard]]);
const mages = new Map(characters.flatMap(({ id, skills }) =>
  skills.filter((skill) => WARDS.has(skill.id)).map((skill) => [id, WARDS.get(skill.id)])));
support(422006, on("useSkill", team, act((c) => {
  const mage = c.e.skillCaller;
  const lost = mages.get(mage.definition.id);
  if (lost && !mage.hasStatus(lost)) c.characterStatus(lost, mage);
})));

const HILICHURLS = [303211, 303212, 303213, 303214];
each(422070, (c) => {
  const free = HILICHURLS.filter((id) => !c.query($.my.summon.def(id)));
  c.summon(c.random(free.length ? free : HILICHURLS));
});

/** Counts down with every skill of its side; main.js ends the game when nothing is left. */
const candle = (id, points) => support(id, part("variable", ["candle", points]),
  on("useSkill", team, when((c) => c.getVariable("candle") > 0), act((c) => c.addVariable("candle", -1))));
candle(422007, 4);
candle(422008, 5);

support(422010, on("dealReaction", team, act((c) => c.heal(2, $.my.character))));

const protection = combatStatus(402027, part("shield", [2, 99]));
support(422049, on("playCard", everybody, when((c) => c.e.who !== c.self.who), act((c) => c.combatStatus(protection))));
support(422053, on("increaseSkillDamage", team, act((c) => c.e.increaseDamage(1))));

status(403002, on("deductOmniDice", when((c) => c.e.isSkillOrTalentOf(master(c))), oncePerRound("easy"),
  act((c) => c.e.deductOmniCost(1))));

status(402002, on("increaseSkillDamage", team, when((c) => c.e.source.isActive()),
  act((c) => c.e.increaseDamage(2))));
/** Only says who starts with the stone; levels.py puts it on the character. */
support(422011);

support(422062, on("selectCard", everybody, when((c) => c.e.who !== c.self.who), act((c) => {
  const flower = c.queryAll($.my.character).find((ch) => ch.variables.fooled);
  if (!flower) return;
  flower.variables.fooled = 0;
  c.damage(Pyro, 2, $.opp.character);
})));

/** Everyone on the other side carries the element, and right after that once more. */
const twice = (id, element) => each(id, (c) => {
  c.apply(element, $.opp.character);
  c.apply(element, $.opp.character);
});
twice(422071, Cryo);
twice(422072, Electro);

/** Counts reactions; main.js ends the game at the sixth. */
support(422012, part("variable", ["entwined", 0], part("range", [6])),
  on("damaged", everybody, when((c) => c.e.reactions.length), act((c) => c.addVariable("entwined", 1))));

/** Takes the damage for its side; main.js ends the game when it is gone. */
support(423005, part("variable", ["endurance", 20]),
  on("decreaseDamaged", team, act((c) => {
    const blocked = Math.min(c.e.value, c.getVariable("endurance"));
    c.e.decreaseDamage(blocked);
    c.addVariable("endurance", -blocked);
    if (c.getVariable("endurance") <= 0) c.dispose();
  })));

support(423007, on("defeated", everybody, when((c) => c.e.target.who !== c.self.who), act((c) => {
  c.generateDice(DiceType.Omni, 1);
  c.drawCards(1);
})));

const shielded = $.my.combatStatus.tag("shield").union($.typeStatus.tag("shield").at($.my.active));
support(423008,
  on("actionPhase", when((c) => c.query(shielded)), act((c) => {
    c.generateDice(DiceType.Omni, 2);
    c.drawCards(2);
  })),
  on("deductOmniDiceCard", oncePerRound("cheaper"), act((c) => c.e.deductOmniCost(2))));

support(423009,
  on("deductOmniDiceSwitch", part("usage", ["perRound", 2], part("name", ["quick"])), act((c) => c.e.deductOmniCost(1))),
  on("increaseSkillDamage", team, when((c) => c.isUsingPlungingSkill(c.e.via)), act((c) => c.e.increaseDamage(2))));

support(423011, on("increaseSkillDamage", team, when((c) => c.e.source.health <= 6), act((c) => c.e.increaseDamage(2))));

support(423012, part("variable", ["extension", 0]),
  on("damaged", everybody, when((c) => c.e.target.who !== c.self.who && c.e.reactions.length), act((c) => {
    c.addVariable("extension", 1);
    if (c.getVariable("extension") < 3) return;
    c.addVariable("extension", -3);
    c.damage(Piercing, 4, $.opp.character);
  })));
