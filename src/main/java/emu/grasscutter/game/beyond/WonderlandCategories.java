package emu.grasscutter.game.beyond;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.utils.JsonUtils;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** The game's own categories and tags of Wonderlands, which also are the filters of its search. */
public final class WonderlandCategories {
    private static final int CATEGORY = 2;
    private static final int PLAYERS = 4;
    private static final int DEVICE = 8;
    private static final int MODE = 10;

    /** What is true for all Wonderlands here: for a single player, and in the classic mode. */
    private static final Set<Integer> ALWAYS = Set.of(40001, 100002);

    private record Row(
            int id,
            @SerializedName("BEMCPOGEDNC") int kind,
            @SerializedName("nameTextMapHash") long nameHash) {}

    private static volatile Map<Integer, Row> rows;
    private static final Map<String, Map<Long, String>> names = new ConcurrentHashMap<>();

    private WonderlandCategories() {}

    /** The English names of the categories. */
    public static List<String> all() {
        return rows().values().stream()
                .filter(row -> row.kind == CATEGORY)
                .map(row -> name(row, "EN"))
                .filter(name -> !name.isEmpty())
                .toList();
    }

    /** One of the game's own names in the language of the game ("de"), any other text unchanged. */
    public static String translate(String text, String gameLanguage) {
        if (text == null || text.isEmpty()) return "";
        return rows().values().stream()
                .filter(row -> name(row, "EN").equalsIgnoreCase(text))
                .map(row -> name(row, textMap(gameLanguage)))
                .filter(name -> !name.isEmpty())
                .findFirst()
                .orElse(text);
    }

    /** Whether a Wonderland belongs to at least one of the chosen filters of the same kind. */
    public static boolean matches(WonderlandLevel level, int kind, Collection<Integer> chosen) {
        if (chosen.isEmpty() || kind == DEVICE) return true;
        if (kind == PLAYERS || kind == MODE) return chosen.stream().anyMatch(ALWAYS::contains);
        var own = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (level.category() != null) own.add(level.category());
        if (level.tags() != null) own.addAll(level.tags());
        return chosen.stream()
                .map(rows()::get)
                .filter(Objects::nonNull)
                .anyMatch(row -> own.contains(name(row, "EN")));
    }

    /** The name of the text file for a language as the game's web services write it. */
    private static String textMap(String gameLanguage) {
        return switch (gameLanguage.toLowerCase(Locale.ROOT)) {
            case "" -> "EN";
            case "zh-cn" -> "CHS";
            case "zh-tw" -> "CHT";
            case "ja" -> "JP";
            case "ko" -> "KR";
            default -> gameLanguage.toUpperCase(Locale.ROOT).replaceAll("[^A-Z]", "");
        };
    }

    private static String name(Row row, String language) {
        return names.computeIfAbsent(
                        language,
                        wanted ->
                                WonderlandBlocks.texts(
                                        new HashSet<>(rows().values().stream().map(Row::nameHash).toList()),
                                        wanted))
                .getOrDefault(row.nameHash, "");
    }

    private static Map<Integer, Row> rows() {
        var loaded = rows;
        if (loaded != null) return loaded;
        loaded = new TreeMap<>();
        try {
            for (var row :
                    JsonUtils.loadToList(
                            WonderlandBlocks.excel("BeyondRecommendFilterName"), Row.class))
                loaded.put(row.id, row);
        } catch (IOException | RuntimeException e) {
            Grasscutter.getLogger().warn("Cannot read the categories of Wonderlands", e);
        }
        rows = loaded;
        return loaded;
    }
}
