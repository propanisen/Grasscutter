package emu.grasscutter.game.gcg;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import emu.grasscutter.net.proto.GCGDuelMessages.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Plays games through the messages of the client. */
final class GcgTableTest {
    static final GcgRules.Deck[] DECKS = {
        new GcgRules.Deck(
                List.of(1301, 1303, 1203),
                List.of(
                        311302, 311302, 213011, 213011, 312302, 312302, 312301, 312301, 312201, 312201,
                        332007, 332007, 322001, 322001, 322007, 322007, 322010, 322010, 332008, 332008,
                        321003, 321003, 321006, 321006, 332001, 332001, 333006, 333006, 331301, 331301),
                false),
        new GcgRules.Deck(
                List.of(1301, 1103, 1501),
                List.of(
                        311101, 311201, 311301, 311401, 311501, 312401, 312301, 312101, 312601, 312201,
                        312501, 312701, 322001, 321004, 321006, 332001, 332002, 333008, 332004, 332006,
                        332012, 332013, 332014, 332008, 332009, 333005, 332007, 332010, 332011, 332005),
                false)
    };

    /** A client that makes the first move the table offers, seen only through the messages. */
    private static final class Client implements GcgRules.Listener {
        final GcgTable table = new GcgTable(0);
        final CompletableFuture<GcgMatch> match = new CompletableFuture<>();
        final CompletableFuture<Integer> end = new CompletableFuture<>();
        final Set<GCGMessage.MessageCase> seen = EnumSet.noneOf(GCGMessage.MessageCase.class);
        final Set<GCGPhaseType> phases = EnumSet.noneOf(GCGPhaseType.class);
        final Random random;
        int strayDamage;
        int choices;
        int opened;

        Client(int seed) {
            this.random = new Random(seed);
        }

        private void take(List<GCGMessagePack> packs) {
            for (var pack : packs) {
                assertTrue(pack.getMsgListCount() > 0, "an empty pack");
                boolean using = false;
                for (var message : pack.getMsgListList()) {
                    if (message.hasUseSkill()) using = true;
                    if (message.hasSkillResult()) {
                        if (!using) strayDamage++;
                    }
                    if (message.hasUseSkillEnd()) {
                        assertTrue(using, "a skill ends that did not begin in its pack");
                        using = false;
                    }
                }
                assertFalse(using, "a skill does not end in its pack");
                for (var message : pack.getMsgListList()) {
                    seen.add(message.getMessageCase());
                    // The client opens these for the player, so they have to ask for something.
                    if (message.hasPhaseChange()
                            && Set.of(GCGPhaseType.GCG_PHASE_TYPE_REDRAW, GCGPhaseType.GCG_PHASE_TYPE_REROLL)
                                    .contains(message.getPhaseChange().getAfterPhase())
                            && message.getPhaseChange().getBeforePhase()
                                    != message.getPhaseChange().getAfterPhase()) opened++;
                    if (message.hasPhaseChange()) phases.add(message.getPhaseChange().getAfterPhase());
                }
            }
        }

        @Override
        public void onNotify(int side, JsonObject data) {
            try {
                take(table.onNotify(data));
            } catch (RuntimeException | AssertionError error) {
                end.completeExceptionally(error);
            }
        }

        @Override
        public void onRequest(int side, JsonObject request) {
            try {
                assertEquals(List.of(), table.differences(request.getAsJsonObject("state")));
                take(table.onRequest(request));
                var answer = decide(request);
                match.thenAccept(game -> game.answer(side, answer));
            } catch (RuntimeException | AssertionError error) {
                end.completeExceptionally(error);
            }
        }

        private JsonObject decide(JsonObject request) {
            var duel = table.duel().build();
            var field = duel.getFieldList(0);
            var operation = GCGOperation.newBuilder();
            var kind = request.get("$case").getAsString();
            if (kind.equals("switchHands") || kind.equals("rerollDice")) choices++;
            switch (kind) {
                case "switchHands" ->
                        operation.setOpRedraw(
                                GCGOperationRedraw.newBuilder()
                                        .addCardList(field.getHandZone().getCardList(1)));
                case "rerollDice" -> {
                    // Some cards let you do this later in a round, when some dice are gone.
                    var places = new ArrayList<Integer>();
                    for (int i = 0; i < field.getDiceSideListCount(); i++) {
                        if (field.getDiceSideListValue(i) != 0) places.add(i);
                    }
                    operation.setOpReroll(
                            GCGOperationReroll.newBuilder()
                                    .addAllDiceIndexList(places.subList(0, Math.min(random.nextInt(3), places.size()))));
                }
                case "chooseActive" -> {
                    var alive =
                            field.getCharacterZone().getCardListList().stream()
                                    .filter(guid -> guid != field.getOnStageCharacterGuid())
                                    .filter(guid -> health(duel, guid) > 0)
                                    .findFirst()
                                    .orElseThrow();
                    operation.setOpSelectOnStage(
                            GCGOperationOnStageSelect.newBuilder().setCardGuid(alive));
                }
                case "action" -> {
                    return act(duel, field);
                }
                default -> {
                    return null;
                }
            }
            return accepted(operation.build());
        }

        private static int health(GCGDuel duel, int guid) {
            return duel.getCardListList().stream()
                    .filter(card -> card.getGuid() == guid)
                    .flatMap(card -> card.getTokenListList().stream())
                    .filter(token -> token.getKey() == GcgTable.HP)
                    .mapToInt(GCGToken::getValue)
                    .sum();
        }

        /** Tries moves in random order with random dice; what does not fit has to be refused. */
        private JsonObject act(GCGDuel duel, GCGPlayerField field) {
            var costs = duel.getCostRevise();
            var places = new ArrayList<Integer>();
            for (int i = 0; i < field.getDiceSideListCount(); i++) {
                if (field.getDiceSideListValue(i) != 0) places.add(i);
            }
            var tries = new ArrayList<GCGOperation>();
            for (int attempt = 0; attempt < 12; attempt++) {
                Collections.shuffle(places, random);
                for (var skill : costs.getAttackCostListList()) {
                    tries.add(
                            GCGOperation.newBuilder()
                                    .setOpAttack(
                                            GCGOperationAttack.newBuilder()
                                                    .setSkillId(skill.getSkillId())
                                                    .addAllCostDiceIndexList(
                                                            pick(places, dice(skill.getCostListList()))))
                                    .build());
                }
                for (var card : costs.getPlayCardCostListList()) {
                    var play =
                            GCGOperationPlayCard.newBuilder()
                                    .setCardGuid(card.getCardGuid())
                                    .addAllCostDiceIndexList(pick(places, dice(card.getCostListList())));
                    if (random.nextBoolean()) {
                        play.addTargetCardGuidList(
                                field.getCharacterZone().getCardList(random.nextInt(3)));
                    }
                    tries.add(GCGOperation.newBuilder().setOpPlayCard(play).build());
                }
                for (var other : costs.getSelectOnStageCostListList()) {
                    if (random.nextInt(4) != 0) continue;
                    tries.add(
                            GCGOperation.newBuilder()
                                    .setOpSelectOnStage(
                                            GCGOperationOnStageSelect.newBuilder()
                                                    .setCardGuid(other.getCardGuid())
                                                    .addAllCostDiceIndexList(
                                                            pick(places, dice(other.getCostListList()))))
                                    .build());
                }
                if (!places.isEmpty() && field.getHandZone().getCardListCount() > 0) {
                    tries.add(
                            GCGOperation.newBuilder()
                                    .setOpReboot(
                                            GCGOperationReboot.newBuilder()
                                                    .addDiceIndexList(places.get(0))
                                                    .addCostCardGuidList(field.getHandZone().getCardList(0)))
                                    .build());
                }
            }
            Collections.shuffle(tries, random);
            for (var operation : tries) {
                var move = table.answer(operation);
                if (move.answer() != null) return move.answer();
                assertTrue(move.error() > 12000, "no reason for refusing " + operation);
            }
            return accepted(
                    GCGOperation.newBuilder()
                            .setOpPass(GCGOperationPass.getDefaultInstance())
                            .build());
        }

        private static int dice(
                List<emu.grasscutter.net.proto.Uint32PairOuterClass.Uint32Pair> cost) {
            return cost.stream()
                    .filter(part -> part.getKey() == 3 || part.getKey() >= 10 && part.getKey() <= 17)
                    .mapToInt(part -> part.getValue())
                    .sum();
        }

        private static List<Integer> pick(List<Integer> places, int count) {
            return places.subList(0, Math.min(count, places.size()));
        }

        private JsonObject accepted(GCGOperation operation) {
            var move = table.answer(operation);
            assertNotNull(move.answer(), () -> move.error() + " for " + operation);
            return move.answer();
        }

        @Override
        public void onEnd(int winner) {
            end.complete(winner);
        }

        @Override
        public void onFailed(String error) {
            end.completeExceptionally(new AssertionError(error));
        }
    }

    @Test
    void theTableStaysTheSameAsInTheRules() throws Exception {
        var seen = EnumSet.noneOf(GCGMessage.MessageCase.class);
        for (int seed = 1; seed <= 12; seed++) {
            var client = new Client(seed);
            client.match.complete(
                    GcgRules.start(
                                    DECKS[seed % 2],
                                    DECKS[(seed / 2) % 2],
                                    seed,
                                    List.of(0),
                                    GcgRules.Skill.HARD,
                                    GcgRules.Mode.DUEL,
                                    client)
                            .get(60, TimeUnit.SECONDS));
            client.end.get(40, TimeUnit.SECONDS);
            assertTrue(
                    client.phases.containsAll(
                            Set.of(
                                    GCGPhaseType.GCG_PHASE_TYPE_REDRAW,
                                    GCGPhaseType.GCG_PHASE_TYPE_ON_STAGE,
                                    GCGPhaseType.GCG_PHASE_TYPE_DICE,
                                    GCGPhaseType.GCG_PHASE_TYPE_REROLL,
                                    GCGPhaseType.GCG_PHASE_TYPE_MAIN,
                                    GCGPhaseType.GCG_PHASE_TYPE_END,
                                    GCGPhaseType.GCG_PHASE_TYPE_FIN)),
                    client.phases.toString());
            seen.addAll(client.seen);
            assertEquals(0, client.strayDamage, "damage outside of a skill");
        }
        assertTrue(
                seen.containsAll(
                        Set.of(
                                GCGMessage.MessageCase.SKILL_RESULT,
                                GCGMessage.MessageCase.TOKEN_CHANGE,
                                GCGMessage.MessageCase.MODIFY_ADD,
                                GCGMessage.MessageCase.COST_DICE,
                                GCGMessage.MessageCase.ADD_DICE,
                                GCGMessage.MessageCase.CHAR_DIE)),
                seen.toString());
    }

    /** Decks that hold every character and every card a player can have, and all special rules. */
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3})
    void everyCardLooksTheSameAsInTheRules(int part) throws Exception {
        List<GcgRules.Deck> decks;
        try (var in = new java.io.InputStreamReader(getClass().getResourceAsStream("/gcg/all-cards.json"))) {
            decks = emu.grasscutter.utils.JsonUtils.loadToList(in, GcgRules.Deck.class);
        }
        // The first throws are omni dice, so that expensive cards are played too.
        var dice = Collections.nCopies(15, Collections.nCopies(8, 8));
        var wrong = new ArrayList<String>();
        for (int i = part; i < decks.size(); i += 4) {
            var rule = List.of(GcgSpecialRulesTest.RULE_CARDS.get(i % GcgSpecialRulesTest.RULE_CARDS.size()));
            var extra = new GcgRules.Extra(rule, null, 1, null, null, null);
            var mode =
                    new GcgRules.Mode(
                            false, false, dice, i % 2 == 0 ? Arrays.asList(extra, null) : Arrays.asList(null, extra), 0);
            var client = new Client(i);
            client.match.complete(
                    GcgRules.start(
                                    decks.get(i),
                                    decks.get((i + 7) % decks.size()),
                                    i,
                                    List.of(0),
                                    GcgRules.Skill.EASY,
                                    mode,
                                    client)
                            .get(60, TimeUnit.SECONDS));
            try {
                client.end.get(60, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                wrong.add("deck " + i + " with rule " + rule + ": " + e.getCause());
            }
        }
        assertEquals(List.of(), wrong);
    }

    /** The opponent throws its dice again with a card; the player has nothing to choose then. */
    @Test
    void theOpponentThrowsAgainAlone() throws Exception {
        var cards = new ArrayList<>(Collections.nCopies(15, 332003));
        cards.addAll(Collections.nCopies(15, 332007));
        var foe = new GcgRules.Deck(List.of(1102, 1601, 1303), cards, false);
        for (int seed = 1; seed <= 3; seed++) {
            var client = new Client(seed);
            client.match.complete(
                    GcgRules.start(
                                    DECKS[0], foe, seed, List.of(0), GcgRules.Skill.NORMAL, GcgRules.Mode.DUEL, client)
                            .get(60, TimeUnit.SECONDS));
            client.end.get(60, TimeUnit.SECONDS);
            assertTrue(client.opened > 1);
            assertTrue(client.opened <= client.choices, client.opened + " of " + client.choices);
        }
    }

    /** Swapped numbers let the client name the phases but never enter them. */
    @Test
    void phasesCarryTheNumbersOfTheClient() {
        assertEquals(8, GCGMsgPhaseChange.BEFORE_PHASE_FIELD_NUMBER);
        assertEquals(11, GCGMsgPhaseChange.AFTER_PHASE_FIELD_NUMBER);
    }

    @Test
    void nobodyMovesWithoutBeingAsked() {
        var pass =
                GCGOperation.newBuilder().setOpPass(GCGOperationPass.getDefaultInstance()).build();
        assertEquals(12003, new GcgTable(0).answer(pass).error());
    }

    @Test
    void diceHaveToPayTheCost() {
        assertTrue(pays("[{type:3,count:1},{type:0,count:2}]", 3, 1, 8));
        assertTrue(pays("[{type:3,count:1},{type:0,count:2}]", 8, 1, 2));
        assertFalse(pays("[{type:3,count:1},{type:0,count:2}]", 4, 1, 2));
        assertFalse(pays("[{type:3,count:1},{type:0,count:2}]", 3, 1));
        assertFalse(pays("[{type:3,count:1}]", 3, 3));
        assertTrue(pays("[{type:8,count:3}]", 5, 5, 8));
        assertFalse(pays("[{type:8,count:3}]", 5, 6, 8));
        assertTrue(pays("[{type:3,count:3},{type:9,count:2}]", 3, 3, 3));
        assertTrue(pays("[]"));
    }

    private static boolean pays(String cost, Integer... dice) {
        var parts = new ArrayList<JsonObject>();
        JsonParser.parseString(cost).getAsJsonArray().forEach(e -> parts.add(e.getAsJsonObject()));
        return GcgTable.pays(parts, List.of(dice));
    }
}
