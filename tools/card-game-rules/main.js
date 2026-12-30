// The side of the card game that runs in the server's script engine. GcgRules.java calls it.
import "./polyfills.js";
import "core-js/actual/symbol/dispose";
import "core-js/actual/symbol/async-dispose";
import "fast-text-encoding";
import "./opponents.js";
import getData from "@gi-tcg/data";
import { CURRENT_VERSION, Game, setAsyncContext } from "@gi-tcg/core";
import { bot, SKILL, WEIGHTS } from "./bot.js";
import { createFoe } from "./foe.js";

setAsyncContext(false);

const games = new Map();

/**
 * Lays the cards of a special rule on the table before the game starts.
 *
 * @param extra for each side {support: [ids], status: [ids for every character], energy,
 *     charged: [[character id, energy]], equip: [[character id, card id]], immune: [character ids]}
 */
function layOut(state, extra) {
  const kind = Object.getOwnPropertySymbols(state)[0];
  let id = state.iterators.id;
  const make = (number) => {
    const definition = state.data.entities.get(number);
    if (!definition) throw new Error(`Unknown card ${number}`);
    return {
      [kind]: "entity", id: id--, definition, entryStatus: state.players[0].characters[0].entryStatus,
      variables: Object.fromEntries(Object.entries(definition.varConfigs).map(([name, { initialValue }]) => [name, initialValue])),
      attachments: [],
    };
  };
  extra.forEach((side, who) => {
    if (!side) return;
    const player = state.players[who];
    for (const card of side.support ?? []) player.supports.push(make(card));
    for (const character of player.characters) {
      const own = character.definition;
      const { variables, entities } = character;
      for (const card of side.status ?? []) entities.push(make(card));
      if (side.immune?.includes(own.id)) entities.push(make(100));
      const energy = (side.energy ?? 0) + (side.charged?.find(([who]) => who === own.id)?.[1] ?? 0);
      if (energy) variables.energy = Math.min(variables.maxEnergy, variables.energy + energy);
    }
    for (const [character, card] of side.equip ?? []) {
      player.characters.find((c) => c.definition.id === character)?.entities.push(make(card));
    }
  });
  state.iterators.id = id;
}

/** Who has won by a special rule, or -1. "guarded" are the sides that must not lose their fulcrum. */
function wonByRule(state, guarded) {
  for (const who of [0, 1]) {
    const { supports } = state.players[who];
    if (supports.some((card) => card.variables.candle === 0 || card.variables.entwined >= 6)) return who;
    if (guarded[who] && !supports.some((card) => card.definition.id === FULCRUM)) return 1 - who;
  }
  return -1;
}
const FULCRUM = 423005;
let events = [];

globalThis.gcg = {
  version: () => CURRENT_VERSION,

  /** Everything that happened since the last call, as JSON: a list of [game, what, side, data]. */
  take() {
    const all = "[" + events.join(",") + "]";
    events = [];
    return all;
  },

  /**
   * Starts a game.
   *
   * @param id the server's number for it
   * @param decks JSON: two of {characters: [3 ids], cards: [30 ids], noShuffle}
   * @param watched JSON: the sides players sit on; the bot plays the others
   * @param skill "easy", "normal" or "hard"
   * @param mode JSON: {adventure, fixedHand, dice, extra}, see GcgRules.Mode
   */
  start(id, decks, seed, watched, skill, mode) {
    const sides = JSON.parse(watched);
    const { adventure = false, dice = [], extra = [], ...rest } = JSON.parse(mode ?? "{}");
    // Without cards there is nothing to swap either.
    const fixedHand = rest.fixedHand || !JSON.parse(decks)[0].cards.length;
    const table = Game.createInitialState({
      data: getData(), decks: JSON.parse(decks), randomSeed: seed,
    });
    layOut(table, extra);
    const game = new Game(table);
    const guarded = [0, 1].map((who) => !!extra[who]?.support?.includes(FULCRUM));
    game.onPause = async (state) => {
      const winner = wonByRule(state, guarded);
      if (winner >= 0 && state.phase !== "gameEnd") game.giveUp(1 - winner);
    };
    if (dice.length) {
      // A lesson talks about certain dice, so the player has to throw them.
      const throws = [...dice];
      const mutator = game.mutator;
      const random = mutator.randomDice.bind(mutator);
      mutator.randomDice = (count, omni) => {
        const next = !omni && count > 0 ? throws.shift() : undefined;
        return next ? [...next.slice(0, count), ...random(Math.max(0, count - next.length))] : random(count, omni);
      };
    }
    const foe = adventure ? createFoe(game) : null;
    const tell = (what, who, data) => events.push(JSON.stringify([id, what, who, data]));
    const failed = (error) => { games.delete(id); tell("failed", -1, String(error?.stack ?? error)); };
    const states = [null, null];
    const entry = { game, auto: [!sides.includes(0), !sides.includes(1)], waiting: [null, null], started: [false, false] };
    const play = (who, request) => {
      // Who lets the server play does not want its mistakes.
      if (who !== 1) return bot(WEIGHTS, who, request, states[who], { tunes: true });
      if (!foe) return bot(WEIGHTS, who, request, states[who], { mistakes: SKILL[skill] ?? 0 });
      const answer = foe.play(request, states[who]);
      if (answer) return answer.used ? (tell("intentionDone", 0, answer.used), answer.move) : answer.move;
      return bot(WEIGHTS, who, request, states[who]);
    };
    // What the client of an adventure does not know: swapped cards and the dice of the opponent.
    const hidden = ({ $case, value: m }) => $case === "handleEvent"
        || fixedHand && $case === "playerStatusChange" && m.status === 2
        || foe && m?.who === 1 && ($case === "resetDice" || $case === "playerStatusChange" && m.status === 3);
    for (const who of [0, 1]) {
      const io = game.players[who].io;
      io.notify = (data) => {
        states[who] = data.state;
        if (!sides.includes(who)) return;
        // Most notifications only say that a rule was looked at. The table itself is big: it goes
        // along at the start and with every request.
        const mutation = data.mutation.filter((m) => !hidden(m.mutation ?? m));
        // A card out of the opponent's hand is reported face down, but its new owner may see it.
        for (const m of mutation) {
          const { $case, value } = m.mutation ?? m;
          if ($case !== "moveEntity" || value.fromWho === value.toWho || value.toWho !== who || value.entity.definitionId) continue;
          const seen = data.state.player[who].handCard.find((card) => card.id === value.entity.id);
          if (seen) value.entity = seen;
        }
        if (foe && mutation.some((m) => (m = m.mutation ?? m).$case === "changePhase" && m.value.newPhase === 3 && m.value.hasChange)) {
          tell("intention", who, foe.plan(data.state.player[1]));
        }
        const first = !entry.started[who];
        entry.started[who] = true;
        if (first) tell("notify", who, { mutation, state: data.state });
        else if (mutation.length) tell("notify", who, { mutation });
      };
      io.rpc = async ({ request }) => {
        if (request.$case === "switchHands" && fixedHand) {
          return { response: { $case: "switchHands", value: { removedHandIds: [] } } };
        }
        if (entry.auto[who]) return play(who, request);
        const answer = await new Promise((resolve) => {
          entry.waiting[who] = resolve;
          tell("request", who, { ...request, state: states[who] });
        });
        // null: the bot makes this one move
        return answer === null ? play(who, request) : answer;
      };
    }
    game.onIoError = failed;
    games.set(id, entry);
    game.start().then((winner) => { games.delete(id); tell("end", winner ?? -1, null); }, failed);
  },

  /** Answers the open request of a side; "null" lets the bot make the move. */
  answer(id, who, json) {
    const entry = games.get(id);
    const resolve = entry?.waiting[who];
    if (!resolve) return false;
    entry.waiting[who] = null;
    resolve(JSON.parse(json));
    return true;
  },

  setAuto(id, who, on) {
    const entry = games.get(id);
    if (!entry) return;
    entry.auto[who] = on;
    if (on) gcg.answer(id, who, "null");
  },

  giveUp(id, who) {
    games.get(id)?.game.giveUp(who);
  },
};
