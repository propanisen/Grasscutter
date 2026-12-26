package emu.grasscutter.game.player;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.world.WeatherData;
import emu.grasscutter.game.props.ClimateType;
import emu.grasscutter.game.props.PlayerProperty;
import emu.grasscutter.game.quest.enums.QuestExec;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.utils.FileUtils;
import java.io.Reader;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntPredicate;

/**
 * The weather of the place the player stands at: Stormterror's Lair, the fog of Tsurumi Island, the
 * desert. The outlines are in {@code Scripts/Scene/<N>/scene<N>_weather_areas.json}, what they mean
 * in WeatherExcelConfigData.
 *
 * <p>Weather set by a quest, a group script or the command goes first until it is cleared. Regions
 * without outlines (everything after Sumeru) keep the client's own weather.
 */
public final class AreaWeather {
    /** What clearing a script's weather and entering a domain leave behind. */
    private static final int CLEARED = 1;

    /**
     * Rain and fog of the Inazuma story and its events. They count as on in the data, and nothing
     * there says when they end, so they would never stop.
     */
    private static final Set<Integer> STORY_WEATHER =
            Set.of(
                    3008, 3009, 3010, 3014, 3015, 3016, 3017, 3136, // rain on Yashiori Island
                    3048, 3049, 3050, 3117); // fog and clouds over Inazuma City and Ritou

    private static final Map<Integer, List<Area>> AREAS = new ConcurrentHashMap<>();

    /** The weather this class set last, by uid. */
    private static final Map<Integer, Integer> APPLIED = new ConcurrentHashMap<>();

    private static volatile Map<Integer, List<Switch>> switches;

    private AreaWeather() {}

    /** One outline on the map, and its heights if it has any. */
    record Area(int id, int priority, SheerCold.Area outline) {}

    /** A quest step that turns a weather area on or off for good. */
    record Switch(int mainQuest, int subQuest, boolean on) {}

    /** Runs with the player's tick. */
    static void onTick(Player player) {
        var scene = player.getScene();
        if (scene == null
                || player.getSceneLoadState() != Player.SceneLoadState.LOADED
                || player.getProperty(PlayerProperty.PROP_IS_WEATHER_LOCKED) != 0) return;
        var areas = AREAS.computeIfAbsent(scene.getId(), AreaWeather::load);
        if (areas.isEmpty()) return;

        int current = player.getWeatherId();
        var data = GameData.getWeatherDataMap().get(current);
        boolean ours = Integer.valueOf(current).equals(APPLIED.get(player.getUid()));
        if (!mayReplace(current, ours, data == null ? 0 : data.getSceneID(), scene.getId())) return;

        int wanted = areaAt(areas, player.getPosition(), id -> isOn(player, id));
        if (wanted == current) return;
        APPLIED.put(player.getUid(), wanted);
        if (wanted == 0) player.setWeather(0, ClimateType.CLIMATE_SUNNY);
        else player.setWeather(wanted);
    }

    /** Only no weather, our own, a cleared one or one of another scene makes way. */
    static boolean mayReplace(int current, boolean ours, int weatherScene, int scene) {
        return current == 0
                || current == CLEARED
                || ours
                || (weatherScene > 0 && weatherScene != scene);
    }

    /** The area with the highest priority at this place that is on, or 0. */
    static int areaAt(List<Area> areas, Position pos, IntPredicate on) {
        if (pos == null) return 0;
        for (var area : areas) {
            if (area.outline().contains(pos.getX(), pos.getY(), pos.getZ())
                    && on.test(area.id())) return area.id();
        }
        return 0;
    }

    private static boolean isOn(Player player, int areaId) {
        var data = GameData.getWeatherDataMap().get(areaId);
        if (data == null || STORY_WEATHER.contains(areaId)) return false;
        boolean on = data.isDefaultValid();
        for (var change : switches().getOrDefault(areaId, List.of())) {
            var main = player.getQuestManager().getMainQuestById(change.mainQuest());
            if (main == null) continue;
            var sub = main.getChildQuestById(change.subQuest());
            boolean done =
                    sub == null
                            ? main.isFinished()
                            : sub.getState() == QuestState.QUEST_STATE_FINISHED;
            if (done) on = change.on();
        }
        return on;
    }

    /** The quest steps that change weather areas, in the order of their ids. */
    private static Map<Integer, List<Switch>> switches() {
        var known = switches;
        if (known != null) return known;
        var found = new HashMap<Integer, List<Switch>>();
        GameData.getQuestDataMap().values().stream()
                .filter(quest -> quest.getFinishExec() != null)
                .sorted(Comparator.comparingInt(quest -> quest.getSubId()))
                .forEach(quest -> {
                    for (var exec : quest.getFinishExec()) {
                        if (exec == null
                                || exec.getType() != QuestExec.QUEST_EXEC_MODIFY_WEATHER_AREA
                                || exec.getParam() == null
                                || exec.getParam().length < 2) continue;
                        readSwitches(exec.getParam()[0], exec.getParam()[1])
                                .forEach((area, on) ->
                                        found.computeIfAbsent(area, id -> new ArrayList<>())
                                                .add(
                                                        new Switch(
                                                                quest.getMainId(),
                                                                quest.getSubId(),
                                                                on)));
                    }
                });
        switches = found;
        return found;
    }

    /** "9016;9001" with "0;1" turns 9016 off and 9001 on. */
    static Map<Integer, Boolean> readSwitches(String areas, String states) {
        var result = new HashMap<Integer, Boolean>();
        var ids = areas.split(";");
        var flags = states.split(";");
        if (ids.length != flags.length) return result;
        try {
            for (int i = 0; i < ids.length; i++) {
                result.put(Integer.parseInt(ids[i].trim()), "1".equals(flags[i].trim()));
            }
        } catch (NumberFormatException e) {
            return Map.of();
        }
        return result;
    }

    private static List<Area> load(int sceneId) {
        var path =
                FileUtils.getScriptPath(
                        "Scene/" + sceneId + "/scene" + sceneId + "_weather_areas.json");
        if (path == null || !Files.isRegularFile(path)) return List.of();
        try (Reader reader = Files.newBufferedReader(path)) {
            return parse(JsonParser.parseReader(reader), GameData.getWeatherDataMap());
        } catch (Exception e) {
            Grasscutter.getLogger().warn("Failed to read weather areas of scene {}", sceneId, e);
            return List.of();
        }
    }

    /** The areas that WeatherExcelConfigData knows, highest priority first. */
    static List<Area> parse(JsonElement root, Map<Integer, WeatherData> weather) {
        var areas = new ArrayList<Area>();
        for (var element : root.getAsJsonArray()) {
            var area = element.getAsJsonObject();
            int id = area.get("area_id").getAsInt();
            var data = weather.get(id);
            if (data == null) continue;
            var points = area.getAsJsonArray("points");
            var xs = new float[points.size()];
            var zs = new float[points.size()];
            for (int i = 0; i < points.size(); i++) {
                xs[i] = points.get(i).getAsJsonObject().get("x").getAsFloat();
                zs[i] = points.get(i).getAsJsonObject().get("y").getAsFloat();
            }
            boolean heights =
                    area.has("isUseHeightBorder") && area.get("isUseHeightBorder").getAsBoolean();
            float bottom =
                    heights && area.has("bottom")
                            ? area.get("bottom").getAsFloat()
                            : Float.NEGATIVE_INFINITY;
            float top =
                    heights && area.has("top")
                            ? area.get("top").getAsFloat()
                            : Float.POSITIVE_INFINITY;
            areas.add(
                    new Area(id, data.getPriority(), new SheerCold.Area(id, bottom, top, xs, zs)));
        }
        areas.sort(
                Comparator.comparingInt((Area area) -> -area.priority())
                        .thenComparingInt(Area::id));
        return areas;
    }
}
