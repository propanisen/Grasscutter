package emu.grasscutter.game.player;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.props.PlayerProperty;
import emu.grasscutter.game.props.SceneType;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.utils.FileUtils;
import java.io.Reader;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sheer Cold (严寒), the gauge of Dragonspine and of a few domains.
 *
 * <p>The server knows where the player is ({@code Scripts/Scene/<N>/scene<N>_climate_areas.json}),
 * keeps the gauge in the player's climate properties, and tells the client which of the three
 * server buffs of {@code ClimateAbility_Cold} is on. The client does the rest with them: it looks
 * for warmth around the character, shows the breath and reports the warmth it found.
 *
 * <p>Snezhnaya has another gauge, see {@link SnezhnayaFrigid}.
 */
public final class SheerCold {
    static final float MAX_METER = 100f;

    /** The client's gauge is full at 10000. */
    private static final int METER_SCALE = 100;

    /** Seconds from warm to frozen: about a hundred. */
    static final float RISE_PER_SECOND = 1f;

    /** Outside a cold area the gauge empties again. */
    static final float FALL_PER_SECOND = 10f;

    /** While the client reports warmth, which it does every 0.2 seconds, the gauge does not rise. */
    private static final long WARM_HOLD_MS = 1200;

    /**
     * "Cold" in the climate properties, the light blue gauge; 3 is the boss cold and 4 the heat
     * (seen in the 7.3 client).
     */
    private static final int CLIMATE_COLD = 1;

    private static final int BUFF_LV1 = 300001;
    private static final int BUFF_LV2 = 300002;
    private static final int BUFF_AREA = 300003;
    private static final int GROUP_LV1 = 30;
    private static final int GROUP_LV2 = 31;
    private static final int GROUP_AREA = 32;

    private static final int SNOW_PLATFORM = 70350091;
    private static final int PLATFORM_ICY = 202;

    private static final Map<Integer, List<Area>> AREAS = new ConcurrentHashMap<>();
    private static final Map<Integer, State> STATES = new ConcurrentHashMap<>();

    private SheerCold() {}

    /** One cold area: an outline on the map between two heights. */
    record Area(int id, float bottom, float top, float[] xs, float[] zs) {
        boolean contains(float x, float y, float z) {
            if (y < bottom || y > top) return false;
            boolean inside = false;
            for (int i = 0, j = xs.length - 1; i < xs.length; j = i++) {
                if (zs[i] > z != zs[j] > z
                        && x < (xs[j] - xs[i]) * (z - zs[i]) / (zs[j] - zs[i]) + xs[i]) {
                    inside = !inside;
                }
            }
            return inside;
        }
    }

    /** One player's gauge. */
    static final class State {
        float meter;
        long lastTick;
        long warmUntil;

        /** Moves the gauge by the time since the last call. */
        void tick(boolean cold, float ratio, long now) {
            // A pause, such as a loading screen, does not count.
            float seconds = lastTick == 0 ? 0 : Math.min(2f, (now - lastTick) / 1000f);
            lastTick = now;
            if (!cold) meter = Math.max(0, meter - FALL_PER_SECOND * seconds);
            else if (now >= warmUntil) add(RISE_PER_SECOND * ratio * seconds);
        }

        /** What the client reports: warmth, as a negative amount. */
        void report(float amount, long now) {
            if (amount < 0) warmUntil = now + WARM_HOLD_MS;
            add(amount);
        }

        private void add(float amount) {
            meter = Math.max(0, Math.min(MAX_METER, meter + amount));
        }
    }

    /** The cold area at this place, or null. */
    static Area areaAt(int sceneId, Position pos) {
        if (pos == null) return null;
        for (var area : AREAS.computeIfAbsent(sceneId, SheerCold::load)) {
            if (area.contains(pos.getX(), pos.getY(), pos.getZ())) return area;
        }
        return null;
    }

    private static List<Area> load(int sceneId) {
        var path =
                FileUtils.getScriptPath(
                        "Scene/" + sceneId + "/scene" + sceneId + "_climate_areas.json");
        if (path == null || !Files.isRegularFile(path)) return List.of();
        try (Reader reader = Files.newBufferedReader(path)) {
            return parse(JsonParser.parseReader(reader));
        } catch (Exception e) {
            Grasscutter.getLogger().warn("Failed to read climate areas of scene {}", sceneId, e);
            return List.of();
        }
    }

    static List<Area> parse(JsonElement root) {
        var areas = new ArrayList<Area>();
        for (var element : root.getAsJsonArray()) {
            var area = element.getAsJsonObject();
            if (!"Cold".equals(area.get("climateType").getAsString())) continue;
            var points = area.getAsJsonArray("points");
            var xs = new float[points.size()];
            var zs = new float[points.size()];
            for (int i = 0; i < points.size(); i++) {
                xs[i] = points.get(i).getAsJsonObject().get("x").getAsFloat();
                zs[i] = points.get(i).getAsJsonObject().get("y").getAsFloat();
            }
            areas.add(
                    new Area(
                            area.get("area_id").getAsInt(),
                            area.get("bottom").getAsFloat(),
                            area.get("top").getAsFloat(),
                            xs,
                            zs));
        }
        return areas;
    }

    /** Runs with the player's tick. */
    static void onTick(Player player) {
        var scene = player.getScene();
        if (scene == null || player.getSceneLoadState() != Player.SceneLoadState.LOADED) return;

        var area = areaAt(scene.getId(), player.getPosition());
        var state = STATES.get(player.getUid());
        if (area == null && state == null) return;
        if (state == null) {
            state = new State();
            STATES.put(player.getUid(), state);
        }
        float meter;
        synchronized (state) {
            state.tick(
                    area != null,
                    area == null ? 1f : riseRatio(player),
                    System.currentTimeMillis());
            meter = state.meter;
        }

        set(player, PlayerProperty.PROP_CUR_CLIMATE_AREA_ID, area == null ? 0 : area.id());
        set(
                player,
                PlayerProperty.PROP_CUR_CLIMATE_AREA_CLIMATE_TYPE,
                area == null ? 0 : CLIMATE_COLD);
        set(player, PlayerProperty.PROP_CUR_CLIMATE_TYPE, meter > 0 ? CLIMATE_COLD : 0);
        set(player, PlayerProperty.PROP_CUR_CLIMATE_METER, Math.round(meter * METER_SCALE));

        buff(player, GROUP_AREA, BUFF_AREA, area != null);
        buff(player, GROUP_LV1, BUFF_LV1, area != null && meter < MAX_METER);
        buff(player, GROUP_LV2, BUFF_LV2, area != null && meter >= MAX_METER);

        if (area == null && meter <= 0) STATES.remove(player.getUid());
    }

    /** A teleport or a new scene warms the team up; the client forgets the buffs with the scene. */
    public static void onEnterSceneDone(Player player) {
        STATES.remove(player.getUid());
        // Left standing, a full gauge would cover Snezhnaya's own one.
        set(player, PlayerProperty.PROP_CUR_CLIMATE_AREA_ID, 0);
        set(player, PlayerProperty.PROP_CUR_CLIMATE_AREA_CLIMATE_TYPE, 0);
        set(player, PlayerProperty.PROP_CUR_CLIMATE_TYPE, 0);
        set(player, PlayerProperty.PROP_CUR_CLIMATE_METER, 0);
        buff(player, GROUP_AREA, BUFF_AREA, false);
        buff(player, GROUP_LV1, BUFF_LV1, false);
        buff(player, GROUP_LV2, BUFF_LV2, false);
    }

    /** The client's AddClimateMeter: a source of warmth is near. */
    public static void onClientMeter(Player player, float amount) {
        var state = STATES.get(player.getUid());
        if (state == null) return;
        synchronized (state) {
            state.report(amount, System.currentTimeMillis());
        }
    }

    /** How fast the gauge rises here, where 1 is standing still in the snow without a meal. */
    private static float riseRatio(Player player) {
        return riseRatio(
                player.getBuffManager().getBuffId(52), onIcyPlatform(player), isSwimming(player));
    }

    /** The shares are those of the client's own abilities, which adds them up. */
    static float riseRatio(int foodBuff, boolean icyPlatform, boolean swimming) {
        float ratio =
                switch (foodBuff) {
                    case 500201 -> 0.7f;
                    case 500202 -> 0.6f;
                    case 500203, 500204 -> 0.5f;
                    default -> 1f;
                };
        if (icyPlatform) ratio += 2f;
        if (swimming) ratio += 1.8f;
        return ratio;
    }

    /** The floor of Peak of Vindagnyr: squares of 10 m that turn warm or icy in the fight. */
    private static boolean onIcyPlatform(Player player) {
        var scene = player.getScene();
        if (scene.getSceneType() != SceneType.SCENE_DUNGEON) return false;
        var pos = player.getPosition();
        for (var entity : scene.getEntities().values()) {
            if (entity instanceof EntityGadget gadget
                    && gadget.getGadgetId() == SNOW_PLATFORM
                    && gadget.getState() == PLATFORM_ICY
                    && Math.abs(gadget.getPosition().getX() - pos.getX()) <= 5
                    && Math.abs(gadget.getPosition().getZ() - pos.getZ()) <= 5) return true;
        }
        return false;
    }

    private static boolean isSwimming(Player player) {
        var avatar = player.getTeamManager().getCurrentAvatarEntity();
        var motion = avatar == null ? null : avatar.getMotionState();
        return motion != null && motion.name().startsWith("MotionState_MOTION_SWIM_");
    }

    private static void set(Player player, PlayerProperty property, int value) {
        if (player.getProperty(property) != value) player.setProperty(property, value);
    }

    private static void buff(Player player, int group, int buffId, boolean on) {
        var buffs = player.getBuffManager();
        boolean has = buffs.getBuffId(group) == buffId;
        if (on && !has) buffs.addBuff(buffId);
        else if (!on && has) buffs.removeBuff(group);
    }
}
