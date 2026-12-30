// Opponent for the card game. It only uses what its own side may see: the state from its
// notifications and the preview the rules give for every possible action.
export const WEIGHTS = {
  damage: 1, kill: 5, aura: 0.3, heal: 0.6, lostHealth: 0.8, lostChar: 6, energy: 0.6,
  status: 1.5, summon: 2.5, support: 2, equip: 2, card: 0.8, dice: 0.35, special: 0.5,
  burst: 1.5, swLow: 2.5, swHealth: 0.25, swBurst: 1.2, swBase: -1.5, tune: 0.4, keepOff: 0.5, fast: 0.3,
  handCost: 3.5, end: 0,
  // only with "tunes"
  place: 4, placeRound: 0.3, hidden: 1, keepCard: 1.3,
};
// What the rules say about a move that is not possible, and the die that fits everything.
const NO_TARGET = 2, NO_DICE = 3, OMNI = 8;
const elementOf = (c) => Math.floor(c.definitionId / 100) % 10;
const alive = (p) => p.character.filter((c) => !c.defeated);

/**
 * How often an opponent plays a move that is only allowed, not good: 0 plays as well as it can.
 * No data says how well the original opponents play, so these values are our own.
 */
export const SKILL = { easy: 0.8, normal: 0.4, hard: 0 };

/** @param tunes plays with everything it has: dice from cards, support cards; the opponents do not */
export function bot(W, who, request, state, { mistakes = 0, tunes = false, random = Math.random } = {}) {
  const { $case: kind, value: q } = request;
  const me = state.player[who], foe = state.player[1 - who];
  const chars = new Map([...me.character, ...foe.character].map((c) => [c.id, c]));
  const own = new Set(me.character.map((c) => c.id));
  const active = chars.get(me.activeCharacterId);
  const answer = (value) => ({ response: { $case: kind, value } });

  // How good a character is on the field: health, a full burst, and not about to fall.
  const field = (c) => (c.health <= 3 ? -W.swLow : 0) + c.health * W.swHealth
      + (c.maxEnergy > 0 && c.energy >= c.maxEnergy ? W.swBurst : 0);

  const effect = (list) => {
    let v = 0;
    const hp = new Map();
    for (const { mutation: { $case: k, value: m } } of list) {
      if (k === "damage") {
        const t = chars.get(m.targetId);
        const mine = own.has(m.targetId);
        const now = hp.get(m.targetId) ?? t?.health ?? 10;
        if (m.damageType === 9) {
          const h = Math.min(m.value, (t?.maxHealth ?? 10) - now);
          hp.set(m.targetId, now + h);
          v += (mine ? 1 : -1) * h * W.heal;
        } else {
          const d = Math.min(m.value, now);
          hp.set(m.targetId, now - d);
          v += mine ? -d * W.lostHealth : d * W.damage;
          if (m.causeDefeated) v += mine ? -W.lostChar : W.kill;
          if (!mine && m.newAura && m.newAura !== m.oldAura) v += W.aura;
        }
      } else if (k === "applyAura") {
        v += own.has(m.targetId) ? -W.aura : W.aura;
      } else if (k === "createEntity") {
        const x = m.where === 3 ? W.summon : m.where === 4 ? W.support : m.where === 5 ? W.card : m.where === 6 ? 0 : W.status;
        v += m.who === who ? x : m.where === 1 || m.where === 2 ? x * 0.5 : -x * 0.5;
      } else if (tunes && k === "moveEntity" && m.toWhere === 4 && m.toWho === who) {
        // A support card pays off every round, so the first rounds are the best time for it.
        v += Math.max(0.5, W.place - W.placeRound * (state.roundNumber - 1));
      } else if (k === "removeEntity" && m.reason !== 1) {
        const x = m.where === 3 ? W.summon : m.where === 4 ? W.support : 0;
        v += m.who === who ? -x : x;
      } else if (k === "modifyEntityVar") {
        if (m.variableName === "energy") v += (own.has(m.entityId) ? 1 : -1) * Math.max(-1, Math.min(2, m.variableValue - m.oldValue)) * W.energy;
      }
    }
    return v;
  };

  if (kind === "chooseActive") {
    const best = q.candidateIds.map((id) => chars.get(id)).sort((a, b) => field(b) - field(a));
    return answer({ activeCharacterId: best[0].id });
  }
  if (kind === "rerollDice") {
    const keep = new Set([8, ...alive(me).filter((c) => c === active || W.keepOff > 0.5).map(elementOf)]);
    if (active) keep.add(elementOf(active));
    return answer({ diceToReroll: me.dice.filter((d) => !keep.has(d)) });
  }
  if (kind === "switchHands") {
    const seen = new Set();
    const bad = me.handCard.filter((c) => {
      const cost = c.definitionCost.reduce((s, x) => s + (x.type === 9 ? 0 : x.count), 0);
      const twice = seen.has(c.definitionId);
      seen.add(c.definitionId);
      return twice || cost >= W.handCost;
    });
    return answer({ removedHandIds: bad.map((c) => c.id) });
  }
  /** How much a card on the hand is worth keeping: nothing if nobody can use it. */
  const worth = (card, actions) => {
    const plays = actions.filter((a) => a.action.$case === "playCard" && a.action.value.cardId === card.id);
    if (plays.every((a) => a.validity === NO_TARGET)) return 0;
    const twice = me.handCard.filter((c) => c.definitionId === card.definitionId).length > 1;
    return twice ? W.keepCard / 2 : W.keepCard;
  };

  /** Turning cards into dice until a skill can be paid: its value and the first step, or null. */
  const tuningFor = (skill) => {
    const need = { any: 0, own: 0 };
    for (const { type, count } of skill.requiredCost) {
      if (type === 9) {
        if (active.energy < count) return null;
      } else if (type === 0) need.any += count;
      else need.own += count;
    }
    const element = elementOf(active);
    const fits = me.dice.filter((d) => d === element || d === OMNI).length;
    const steps = need.own - fits;
    const tunings = q.action.map((a, i) => ({ a, i })).filter(({ a }) => !a.validity && a.action.$case === "elementalTuning")
      .map(({ a, i }) => {
        const card = me.handCard.find((c) => c.id === a.action.value.removedCardId);
        return { i, dice: a.autoSelectedDice, worth: card ? worth(card, q.action) : W.card };
      }).sort((a, b) => a.worth - b.worth);
    if (steps < 1 || steps > tunings.length || need.own + need.any > me.dice.length) return null;
    const v = effect(skill.preview) - (need.own + need.any) * W.dice
        + (skill.requiredCost.some((c) => c.type === 9) ? W.burst : W.energy)
        - tunings.slice(0, steps).reduce((sum, t) => sum + t.worth, 0);
    return { v, move: { chosenActionIndex: tunings[0].i, usedDice: tunings[0].dice } };
  };

  if (kind === "action") {
    const usable = new Set(q.action.filter((a) => !a.validity).map((a) => a.action.$case));
    if (mistakes > 0 && random() < mistakes) {
      // A beginner's move: any skill or card, never giving the dice away for nothing.
      const any = q.action.map((a, i) => ({ a, i })).filter(({ a }) => !a.validity
          && (a.action.$case === "useSkill" || a.action.$case === "playCard" && !a.action.value.willBeEffectless));
      if (any.length) {
        const { a, i } = any[Math.floor(random() * any.length)];
        return answer({ chosenActionIndex: i, usedDice: a.autoSelectedDice });
      }
    }
    let best = null;
    const plans = [];
    q.action.forEach((a, i) => {
      const { $case: k, value: x } = a.action;
      if (tunes && k === "useSkill" && a.validity === NO_DICE) {
        const plan = tuningFor(a);
        if (plan) plans.push(plan);
      }
      if (a.validity) return;
      const cost = a.autoSelectedDice.length;
      let v = effect(a.preview) - cost * W.dice + (a.isFast ? W.fast : 0);
      if (k === "declareEnd") v = W.end;
      else if (k === "switchActive") {
        v = W.swBase + field(chars.get(x.characterId)) - field(active) - cost * W.dice;
      } else if (k === "useSkill") {
        if (a.requiredCost.some((c) => c.type === 9)) v += W.burst;
        else v += W.energy;
      } else if (k === "playCard") {
        if (x.willBeEffectless) v = -5;
        else {
          const card = me.handCard.find((c) => c.id === x.cardId);
          if (card?.equipment) {
            const t = chars.get(x.targetIds[0]);
            const has = t?.entity.some((e) => e.equipment === card.equipment);
            v += (has ? -W.equip : W.equip) + (t && t.id === me.activeCharacterId ? W.special : 0);
          } else if (!a.preview.length) v += W.special;
          // Drawing cards or cheaper skills do not show in the preview.
          else if (tunes && !a.preview.some(({ mutation: m }) => !["removeEntity", "modifyEntityVar"].includes(m.$case))) v += W.hidden;
        }
      } else if (k === "elementalTuning") {
        // Only worth a card if it brings a skill the dice do not pay for yet.
        v = usable.has("useSkill") || me.dice.length < 3 ? -3 : W.tune;
      }
      if (!best || v > best.v) best = { v, i, dice: a.autoSelectedDice };
    });
    const plan = plans.sort((a, b) => b.v - a.v)[0];
    if (plan && plan.v > best.v) return answer(plan.move);
    return answer({ chosenActionIndex: best.i, usedDice: best.dice });
  }
  if (kind === "selectCard") return answer({ selectedDefinitionId: q.candidateDefinitionIds[0] });
  return answer({ selectedIndex: 0 });
}
