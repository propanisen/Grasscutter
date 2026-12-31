package emu.grasscutter.game.gcg;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The special rules of single duels, played with the starting deck on both sides. */
final class GcgSpecialRulesTest {
    private static final GcgRules.Deck STARTER =
            new GcgRules.Deck(
                    List.of(1301, 1303, 1203),
                    List.of(
                            311302, 311302, 213011, 213011, 312302, 312302, 312301, 312301, 312201,
                            312201, 332007, 332007, 322001, 322001, 322007, 322007, 322010, 322010,
                            332008, 332008, 321003, 321003, 321006, 321006, 332001, 332001, 333006,
                            333006, 331301, 331301),
                    false);

    static final List<Integer> RULE_CARDS =
            List.of(
                    421001, 421003, 421005, 421006, 421007, 421008, 421009, 421012, 422002, 422005,
                    422006, 422007, 422008, 422010, 422011, 422012, 422033, 422049, 422053, 422062,
                    422070, 422071, 422072, 423005, 423007, 423008, 423009, 423011, 423012);

    private static final class Table implements GcgRules.Listener {
        final CompletableFuture<Integer> end = new CompletableFuture<>();
        final CompletableFuture<JsonObject> first = new CompletableFuture<>();
        final List<String> seen = new CopyOnWriteArrayList<>();

        @Override
        public void onNotify(int side, JsonObject data) {
            if (data.has("state")) first.complete(data.getAsJsonObject("state"));
            seen.add(data.toString());
        }

        @Override
        public void onRequest(int side, JsonObject request) {}

        @Override
        public void onEnd(int winner) {
            end.complete(winner);
        }

        @Override
        public void onFailed(String error) {
            end.completeExceptionally(new AssertionError(error));
            first.completeExceptionally(new AssertionError(error));
        }
    }

    private static GcgRules.Extra extra(
            List<Integer> support, List<Integer> status, int energy, List<List<Integer>> equip) {
        return new GcgRules.Extra(support, status, energy, null, equip, null);
    }

    private static Table play(GcgRules.Extra own, GcgRules.Extra other, int seed) throws Exception {
        var table = new Table();
        var mode =
                GcgSpecialRules.addTo(
                        GcgRules.Mode.DUEL, new GcgSpecialRules.Rules(1, own, other));
        GcgRules.start(STARTER, STARTER, seed, List.of(0), GcgRules.Skill.NORMAL, mode, table)
                .get(60, TimeUnit.SECONDS)
                .setAuto(0, true);
        return table;
    }

    @Test
    void everyRuleCardIsPlayable() throws Exception {
        var tables = new LinkedHashMap<Integer, Table>();
        for (int card : RULE_CARDS) {
            tables.put(card, play(null, extra(List.of(card), null, 0, null), card));
        }
        for (var entry : tables.entrySet()) {
            var table = entry.getValue();
            assertNotNull(table.end.get(60, TimeUnit.SECONDS), "rule " + entry.getKey());
            assertTrue(
                    table.first.get().toString().contains(":" + entry.getKey()),
                    "rule " + entry.getKey() + " lies on the table");
        }
    }

    @Test
    void charactersStartWithEnergyStatusAndEquipment() throws Exception {
        var table =
                play(extra(null, List.of(403002), 1, List.of(List.of(1303, 213011))), null, 3);
        var me = table.first.get(30, TimeUnit.SECONDS).getAsJsonArray("player").get(0);
        assertEquals(3, me.toString().split(":403002", -1).length - 1);
        for (var character : me.getAsJsonObject().getAsJsonArray("character")) {
            assertEquals(1, character.getAsJsonObject().get("energy").getAsInt());
        }
        assertNotNull(table.end.get(60, TimeUnit.SECONDS));
    }

    @Test
    void theFirstPlayerLosesWhenTheCandleOfTheOpponentIsBurntDown() throws Exception {
        // Both play the same deck, so without the rule each of them would win some games.
        for (int seed = 1; seed <= 4; seed++) {
            var table = play(null, extra(List.of(422007), null, 0, null), seed);
            assertEquals(1, table.end.get(60, TimeUnit.SECONDS));
        }
    }

    @Test
    void whoLosesTheFulcrumLosesTheDuel() throws Exception {
        // It takes the damage for the first player: that side wins, or the fulcrum is used up.
        boolean lost = false;
        for (int seed = 1; seed <= 6; seed++) {
            var table = play(extra(List.of(423005), null, 0, null), null, seed);
            int winner = table.end.get(60, TimeUnit.SECONDS);
            boolean gone = table.seen.stream().anyMatch(data -> data.contains("\"endurance\",\"variableValue\":0"));
            if (gone) assertEquals(1, winner);
            lost |= gone;
        }
        assertTrue(lost, "no game used it up");
    }

    @Test
    void sixReactionsWinTheDuel() throws Exception {
        for (int seed = 1; seed <= 4; seed++) {
            var table = play(null, extra(List.of(422012), null, 0, null), seed);
            boolean full = table.seen.stream().anyMatch(data -> data.contains("\"entwined\",\"variableValue\":6"));
            if (full) assertEquals(1, table.end.get(60, TimeUnit.SECONDS));
        }
    }

    /** Whoever takes the whopperflower's disguise for a real card gives it energy and gets hurt. */
    @Test
    void theDisguiseOfTheWhopperflower() throws Exception {
        var foe = new GcgRules.Deck(List.of(3309, 3108, 3309), STARTER.cards(), false);
        var mode =
                GcgSpecialRules.addTo(
                        GcgRules.Mode.DUEL,
                        new GcgSpecialRules.Rules(1, null, extra(List.of(422062), null, 0, null)));
        // The cards the client gets are real ones. Not every duel comes to the point where the
        // disguise is offered: it depends on when the automatic play takes over.
        boolean offered = false;
        for (int seed = 5; seed <= 10 && !offered; seed++) {
            var table = new Table();
            GcgRules.start(STARTER, foe, seed, List.of(0), GcgRules.Skill.NORMAL, mode, table)
                    .get(60, TimeUnit.SECONDS)
                    .setAuto(0, true);
            assertNotNull(table.end.get(60, TimeUnit.SECONDS));
            offered =
                    table.seen.stream()
                            .anyMatch(data -> data.matches("(?s).*:1330(8[5-9]|9\\d)\\b.*"));
        }
        assertTrue(offered);
    }

    @Test
    void theFileIsRead(@TempDir Path folder) throws Exception {
        var file = folder.resolve("rules.json");
        Files.writeString(
                file,
                "[{\"game\": 7, \"own\": {\"energy\": 1}, \"other\": {\"support\": [421001]}}]");
        var rules = GcgSpecialRules.load(file);
        assertEquals(1, rules.get(7).own().energy());
        assertEquals(List.of(421001), rules.get(7).other().support());
        assertSame(GcgRules.Mode.DUEL, GcgSpecialRules.addTo(GcgRules.Mode.DUEL, rules.get(8)));
        assertTrue(GcgSpecialRules.load(folder.resolve("missing.json")).isEmpty());
    }
}
