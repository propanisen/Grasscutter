package emu.grasscutter.game.city;

import com.google.gson.reflect.TypeToken;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.database.DatabaseHelper;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.world.NodKraiExploreSpawnHelper;
import emu.grasscutter.utils.*;
import java.nio.file.*;
import java.util.*;

/**
 * How much of the open world a player has explored. The scene scripts name the points of each chest
 * and oculus; the resource pack collects them in Server/exploration.json. The chests of the later
 * regions come from lists of map points; there each one is a group of its own with the config 0.
 */
public final class Exploration {
    static final String FILE = "Server/exploration.json";

    /** One chest or oculus: its config in the group, the area it counts for and its points. */
    record Point(int config, int area, int points) {}

    private static volatile Map<Integer, List<Point>> places;

    private Exploration() {}

    private static Map<Integer, List<Point>> places() {
        if (places == null) places = load(FileUtils.getResourcePath(FILE));
        return places;
    }

    static Map<Integer, List<Point>> load(Path file) {
        if (!Files.exists(file)) {
            Grasscutter.getLogger().warn("{} is missing: update the resource pack", FILE);
            return Map.of();
        }
        try {
            var type = new TypeToken<Map<Integer, int[][]>>() {}.getType();
            Map<Integer, int[][]> rows =
                    JsonUtils.decode(Files.readString(file), type);
            var result = new HashMap<Integer, List<Point>>();
            rows.forEach(
                    (group, points) ->
                            result.put(
                                    group,
                                    Arrays.stream(points)
                                            .map(p -> new Point(p[0], p[1], p[2]))
                                            .toList()));
            return result;
        } catch (Exception exception) {
            Grasscutter.getLogger().error("Could not read {}", file, exception);
            return Map.of();
        }
    }

    /** The points of every area, as many as this server can hand out. */
    static Map<Integer, Integer> available(Map<Integer, List<Point>> places) {
        var sums = new HashMap<Integer, Integer>();
        places.values().forEach(list -> list.forEach(p -> sums.merge(p.area(), p.points(), Integer::sum)));
        return sums;
    }

    static Map<Integer, Integer> found(
            Map<Integer, List<Point>> places, Map<Integer, Set<Integer>> collected) {
        var sums = new HashMap<Integer, Integer>();
        collected.forEach(
                (group, configs) -> {
                    for (var point : places.getOrDefault(group, List.of()))
                        if (configs.contains(point.config()))
                            sums.merge(point.area(), point.points(), Integer::sum);
                });
        return sums;
    }

    /** What the player has collected, area by area. */
    public static Map<Integer, Integer> found(Player player) {
        var collected =
                new HashMap<>(DatabaseHelper.collectedInGroups(player.getUid(), places().keySet()));
        for (int group : NodKraiExploreSpawnHelper.claimedGroups(player.getUid()))
            collected.put(group, Set.of(0));
        return found(places(), collected);
    }

    /** Whether anything in these areas counts. */
    public static boolean isKnown(Collection<Integer> areas) {
        var available = available(places());
        return areas.stream().anyMatch(available::containsKey);
    }

    /** The explored share of these areas together, 0 to 100. */
    public static int percent(Map<Integer, Integer> found, Collection<Integer> areas) {
        return percent(found, available(places()), areas);
    }

    static int percent(
            Map<Integer, Integer> found, Map<Integer, Integer> available, Collection<Integer> areas) {
        int have = 0, all = 0;
        for (int area : areas) {
            int total = total(area, available.getOrDefault(area, 0));
            have += Math.min(found.getOrDefault(area, 0), total);
            all += total;
        }
        return all == 0 ? 0 : (int) (have * 100L / all);
    }

    /** The game's own total, unless the scripts have fewer points: 100 % stays within reach. */
    private static int total(int area, int available) {
        var data = GameData.getExploreAreaTotalExpDataMap().get(area);
        return data == null ? available : Math.min(data.getTotalExp(), available);
    }

    /** Rounded up: the map cuts off the fraction, and 3 % would show as 2 %. */
    static int mapPoints(int total, int percent) {
        return (total * percent + 99) / 100;
    }

    /** The points of one area as the map of the client counts them. */
    public static int mapPoints(Map<Integer, Integer> found, int area) {
        var data = GameData.getExploreAreaTotalExpDataMap().get(area);
        return data == null ? 0 : mapPoints(data.getTotalExp(), percent(found, List.of(area)));
    }
}
