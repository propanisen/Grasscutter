package emu.grasscutter.game.gcg;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.utils.*;
import java.nio.file.*;
import java.util.*;

/**
 * The special rules of single duels: cards that lie on the table, energy and talents at the start.
 * The game's tables only describe them in the text of a duel; {@code Server/card_game_rules.json}
 * in the resource pack, made by {@code tools/card-game-rules/levels.py}, holds them as numbers.
 */
final class GcgSpecialRules {
    static final String FILE = "Server/card_game_rules.json";

    /** The rules of a game for the player and for the opponent; a side without any is null. */
    record Rules(int game, GcgRules.Extra own, GcgRules.Extra other) {}

    private static volatile Map<Integer, Rules> rules;

    private GcgSpecialRules() {}

    static GcgRules.Mode addTo(GcgRules.Mode mode, int game) {
        var known = rules;
        if (known == null) rules = known = load(FileUtils.getResourcePath(FILE));
        return addTo(mode, known.get(game));
    }

    static GcgRules.Mode addTo(GcgRules.Mode mode, Rules rules) {
        if (rules == null) return mode;
        return new GcgRules.Mode(
                mode.adventure(),
                mode.fixedHand(),
                mode.dice(),
                Arrays.asList(rules.own, rules.other),
                mode.first());
    }

    static Map<Integer, Rules> load(Path file) {
        var result = new HashMap<Integer, Rules>();
        if (!Files.isRegularFile(file)) {
            Grasscutter.getLogger()
                    .warn("{} is missing: update the resource pack for the special card game rules.", file);
            return result;
        }
        try (var in = Files.newBufferedReader(file)) {
            for (var rule : JsonUtils.loadToList(in, Rules.class)) result.put(rule.game, rule);
        } catch (Exception e) {
            Grasscutter.getLogger().error("Could not read the special card game rules in " + file, e);
        }
        return result;
    }
}
