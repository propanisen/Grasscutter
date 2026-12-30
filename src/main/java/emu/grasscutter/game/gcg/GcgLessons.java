package emu.grasscutter.game.gcg;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.utils.*;
import java.nio.file.*;
import java.util.*;

/**
 * What the lessons of the card game need besides their decks. The client explains certain dice and
 * certain cards, so the server has to deal exactly these. {@code Server/card_game_lessons.json} in
 * the resource pack names them; it follows the texts of the lessons.
 */
final class GcgLessons {
    static final String FILE = "Server/card_game_lessons.json";

    /** The rules count the elements in this order, beginning with 1. */
    private static final List<String> DICE =
            List.of("CRYO", "HYDRO", "PYRO", "ELECTRO", "ANEMO", "GEO", "DENDRO", "OMNI");

    /**
     * @param game the number of the game
     * @param fixedHand the player cannot swap cards at the start
     * @param first the character that already stands in front; the player chooses if it is missing
     * @param dice what the player throws, one list for every throw
     */
    record Lesson(int game, boolean fixedHand, int first, List<List<String>> dice) {}

    private static volatile Map<Integer, Lesson> lessons;

    private GcgLessons() {}

    static GcgRules.Mode modeOf(int game, boolean adventure) {
        var known = lessons;
        if (known == null) lessons = known = load(FileUtils.getResourcePath(FILE));
        return mode(known.get(game), adventure);
    }

    static GcgRules.Mode mode(Lesson lesson, boolean adventure) {
        if (lesson == null) return new GcgRules.Mode(adventure, false, List.of(), List.of(), 0);
        var dice =
                lesson.dice == null
                        ? List.<List<Integer>>of()
                        : lesson.dice.stream()
                                .map(roll -> roll.stream().map(die -> DICE.indexOf(die) + 1).toList())
                                .toList();
        if (dice.stream().anyMatch(roll -> roll.contains(0))) {
            throw new IllegalArgumentException("unknown die in lesson " + lesson.game);
        }
        return new GcgRules.Mode(adventure, lesson.fixedHand, dice, List.of(), lesson.first);
    }

    static Map<Integer, Lesson> load(Path file) {
        var result = new HashMap<Integer, Lesson>();
        if (!Files.isRegularFile(file)) {
            Grasscutter.getLogger()
                    .warn("{} is missing: update the resource pack for the card game lessons.", file);
            return result;
        }
        try (var in = Files.newBufferedReader(file)) {
            for (var lesson : JsonUtils.loadToList(in, Lesson.class)) result.put(lesson.game, lesson);
        } catch (Exception e) {
            Grasscutter.getLogger().error("Could not read the card game lessons in " + file, e);
        }
        return result;
    }
}
