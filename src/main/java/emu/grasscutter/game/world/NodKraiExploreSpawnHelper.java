package emu.grasscutter.game.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.proto.VisionTypeOuterClass.VisionType;
import emu.grasscutter.utils.FileUtils;
import emu.grasscutter.utils.logging.SilentErrors;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Puts the exploration points of a map near the players where the scene scripts have none: Nod-Krai,
 * Fontaine, Natlan and northern Sumeru (oculi and chests), and local specialties. Snezhnaya needs no
 * list, its scripts have every oculus and chest.
 */
public final class NodKraiExploreSpawnHelper {
    private static final double NEAR_DIST = 120.0;
    private static final double LEAVE_DIST = 200.0;
    private static final long CHECK_INTERVAL_MS = 2500L;
    private static final int SYNTH_GROUP_BASE = 910700000;
    private static final Path POINTS_FILE = FileUtils.getDataPath("nodkrai_explore_points.json");
    private static final Path MATERIALS_FILE =
            FileUtils.getDataPath("specialty_materials_points.json");
    private static final Path REGION_POINTS_FILE =
            FileUtils.getDataPath("region_explore_points.json");

    private static volatile List<ExplorePoint> points;
    private static final ConcurrentHashMap<Integer, Long> lastCheckMs =
            new ConcurrentHashMap<Integer, Long>();
    private static final ExploreClaims claims =
            new ExploreClaims(
                    Path.of("data", "explore_claimed.json"),
                    Path.of("data", "nodkrai_explore_claimed.json"),
                    Path.of("data", "snezhnaya_explore_claimed.json"));

    private NodKraiExploreSpawnHelper() {}

    /** The groups of the map points this player has used up, as Server/exploration.json names them. */
    public static List<Integer> claimedGroups(int uid) {
        return claims.of(uid).stream().map(id -> SYNTH_GROUP_BASE + id).toList();
    }

    public static final class ExplorePoint {
        public final int id;
        public final String kind;
        public final int gadgetId;
        public final int pointType;
        public final int itemId;
        public final String sourceRegion;
        public final Position pos;

        public ExplorePoint(int id, String kind, int gadgetId, int pointType, Position pos) {
            this(id, kind, gadgetId, pointType, 0, pos);
        }

        public ExplorePoint(
                int id, String kind, int gadgetId, int pointType, int itemId, Position pos) {
            this(id, kind, gadgetId, pointType, itemId, null, pos);
        }

        public ExplorePoint(
                int id,
                String kind,
                int gadgetId,
                int pointType,
                int itemId,
                String sourceRegion,
                Position pos) {
            this.id = id;
            this.kind = kind;
            this.gadgetId = gadgetId;
            this.pointType = pointType;
            this.itemId = itemId;
            this.sourceRegion = sourceRegion;
            this.pos = pos;
        }
    }

    static void ensureLoaded() {
        if (points != null) return;
        synchronized (NodKraiExploreSpawnHelper.class) {
            if (points != null) return;
            ArrayList<ExplorePoint> list = new ArrayList<ExplorePoint>();
            loadPointsFile(POINTS_FILE, list);
            loadPointsFile(MATERIALS_FILE, list);
            loadPointsFile(REGION_POINTS_FILE, list);
            points = List.copyOf(list);
            Grasscutter.getLogger()
                    .info("NodKraiExploreSpawnHelper loaded {} explore points", points.size());
        }
    }

    private static void loadPointsFile(Path file, ArrayList<ExplorePoint> list) {
        try {
            if (!Files.isRegularFile(file)) {
                Grasscutter.getLogger()
                        .warn("{} is missing. Please update the resource pack.", file);
                return;
            }
            String raw = Files.readString(file, StandardCharsets.UTF_8);
            JsonArray arr = JsonParser.parseString(raw).getAsJsonArray();
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) continue;
                JsonObject o = el.getAsJsonObject();
                list.add(
                        new ExplorePoint(
                                o.get("id").getAsInt(),
                                o.has("kind") ? o.get("kind").getAsString() : "chest",
                                o.get("gadgetId").getAsInt(),
                                o.has("pointType") ? o.get("pointType").getAsInt() : 0,
                                o.has("itemId") ? o.get("itemId").getAsInt() : 0,
                                o.has("region") && !o.get("region").isJsonNull()
                                        ? o.get("region").getAsString()
                                        : file.equals(POINTS_FILE) ? "nodkrai" : null,
                                new Position(
                                        o.get("x").getAsFloat(),
                                        o.get("y").getAsFloat(),
                                        o.get("z").getAsFloat())));
            }
        } catch (Exception e) {
            Grasscutter.getLogger()
                    .warn("NodKraiExploreSpawnHelper load {} failed: {}", file, e.toString());
        }
    }

    public static void markClaimed(EntityGadget gadget) {
        if (gadget == null) return;
        int gid = gadget.getGroupId();
        int id = gid - SYNTH_GROUP_BASE;
        if (gid < SYNTH_GROUP_BASE || gid >= SYNTH_GROUP_BASE + 100000) {
            // The one of the scripts was used up; its point must not offer it again.
            id = pointOfScripted(gadget);
            if (id < 0) return;
            gid = SYNTH_GROUP_BASE + id;
        }
        if (claims.add(hostUid(gadget.getScene()), id)) {
            try {
                Scene scene = gadget.getScene();
                if (scene != null) {
                    removeGroupEntities(scene, gid);
                }
            } catch (Throwable ignored) {
                SilentErrors.note(ignored);
            }
            Grasscutter.getLogger()
                    .info("NodKraiExploreSpawnHelper claimed id={}", id);
        }
    }

    /** The nearest open point that marks this chest or oculus, or -1. */
    private static int pointOfScripted(EntityGadget gadget) {
        if (gadget.getScene() == null
                || gadget.getScene().getId() != 3
                || !ScriptedPoints.isScripted(gadget)) return -1;
        ensureLoaded();
        int host = hostUid(gadget.getScene());
        int nearest = -1;
        double best = ScriptedPoints.SAME_PLACE_RANGE;
        for (ExplorePoint ep : points) {
            if (!ScriptedPoints.isSameKind(gadget, ep) || claims.contains(host, ep.id)) continue;
            double distance = gadget.getPosition().computeDistance(ep.pos);
            if (distance <= best) {
                best = distance;
                nearest = ep.id;
            }
        }
        return nearest;
    }

    /** The player whose world this is; chests opened there stay for everybody else. */
    private static int hostUid(Scene scene) {
        if (scene == null || scene.getWorld() == null || scene.getWorld().getHost() == null)
            return 0;
        return scene.getWorld().getHost().getUid();
    }

    private static boolean isChestPoint(ExplorePoint ep) {
        return ep.kind != null && ep.kind.startsWith("chest");
    }

    public static void ensureNearby(Scene scene) {
        if (scene == null || scene.getId() != 3) return;
        if (scene.getPlayers() == null || scene.getPlayers().isEmpty()) return;
        ensureLoaded();
        if (points == null || points.isEmpty()) return;

        long now = System.currentTimeMillis();
        for (Player player : scene.getPlayers()) {
            if (player == null || player.getPosition() == null) continue;
            Long last = lastCheckMs.get(player.getUid());
            if (last != null && now - last < CHECK_INTERVAL_MS) continue;
            lastCheckMs.put(player.getUid(), now);

            Position ppos = player.getPosition();
            if (!inExploreBand(ppos)) continue;

            int host = hostUid(scene);
            var scripted = ScriptedPoints.in(scene);
            for (ExplorePoint ep : points) {
                try {
                    double d = ppos.computeDistance(ep.pos);
                    if (d > LEAVE_DIST) {
                        continue;
                    }
                    if (d > NEAR_DIST) continue;

                    if (claims.contains(host, ep.id)) continue;
                    if (ScriptedPoints.hasOneAt(scripted, ep)) {
                        // The scripts have this chest or oculus themselves.
                        removeGroupEntities(scene, SYNTH_GROUP_BASE + ep.id);
                        continue;
                    }
                    if (hasAlive(scene, ep)) continue;
                    spawnOne(scene, ep);
                } catch (Throwable t) {
                    Grasscutter.getLogger()
                            .debug(
                                    "NodKraiExploreSpawnHelper spawn fail id {}: {}",
                                    ep.id,
                                    t.toString());
                }
            }
        }

        // Despawn far entities
        try {
            Set<Integer> farGroups = ConcurrentHashMap.newKeySet();
            for (GameEntity ge : new ArrayList<GameEntity>(scene.getEntities().values())) {
                int gid = ge.getGroupId();
                if (gid < SYNTH_GROUP_BASE || gid >= SYNTH_GROUP_BASE + 100000) continue;
                boolean nearAny = false;
                for (Player player : scene.getPlayers()) {
                    if (player == null || player.getPosition() == null) continue;
                    if (player.getPosition().computeDistance(ge.getPosition()) <= LEAVE_DIST) {
                        nearAny = true;
                        break;
                    }
                }
                if (!nearAny) {
                    farGroups.add(gid);
                }
            }
            for (Integer gid : farGroups) {
                removeGroupEntities(scene, gid.intValue());
            }
        } catch (Throwable ignored) {
            SilentErrors.note(ignored);
        }
    }

    private static void removeGroupEntities(Scene scene, int groupId) {
        for (GameEntity ge : new ArrayList<GameEntity>(scene.getEntities().values())) {
            if (ge.getGroupId() == groupId) {
                // VISION_REMOVE: opened chests vanish for the client (VISION_DIE leaves them).
                scene.removeEntity(ge, VisionType.VisionType_VISION_REMOVE);
            }
        }
    }

    private static boolean inExploreBand(Position pos) {
        if (pos == null) return false;
        if (pos.getZ() >= 8800.0f) return true; // Nod-Krai
        // Fontaine (incl. 4.0-4.6 Remuria / Nostoi)
        if (pos.getZ() >= 2700.0f
                && pos.getZ() <= 5600.0f
                && pos.getX() >= 1000.0f
                && pos.getX() <= 5200.0f) {
            return true;
        }
        // Natlan
        if (pos.getZ() >= 6000.0f
                && pos.getZ() <= 11000.0f
                && pos.getX() >= -4000.0f
                && pos.getX() <= 2000.0f) {
            return true;
        }
        // Sumeru 3.6 (Girdle of the Sands / desert north)
        if (pos.getZ() >= 5200.0f
                && pos.getZ() <= 7200.0f
                && pos.getX() >= -500.0f
                && pos.getX() <= 1500.0f) {
            return true;
        }
        return false;
    }

    private static boolean hasAlive(Scene scene, ExplorePoint ep) {
        int wantGroup = SYNTH_GROUP_BASE + ep.id;
        int wantGadget = resolveGadgetId(ep.gadgetId);
        for (GameEntity ge : scene.getEntities().values()) {
            if (!(ge instanceof EntityGadget)) continue;
            EntityGadget eg = (EntityGadget) ge;
            if (!eg.isAlive()) continue;
            if (eg.getGroupId() == wantGroup
                    && (eg.getGadgetId() == wantGadget || eg.getGadgetId() == ep.gadgetId)) {
                return true;
            }
        }
        return false;
    }

    /** Map older Default_Lv chest ids (no TextMap interact name) to world chests with names. */
    private static int resolveGadgetId(int gadgetId) {
        switch (gadgetId) {
            case 70210011:
                return 70211101; // common chest
            case 70210021:
                return 70211111; // exquisite chest
            case 70210031:
                return 70211121; // precious chest
            case 70210041:
            case 70210051:
                return 70211131; // luxurious chest
            default:
                return gadgetId;
        }
    }

    /*
     * The escaped literals in the drop-tag methods below are keys into data/ChestDrop.json, whose
     * index values are Chinese (215 of them). They are data identifiers, not display text -
     * translating them would make DropSystem.queryDropData miss and silently drop no loot at all.
     * Written as escapes so this source stays pure ASCII while the keys remain byte-identical.
     */
    /** Region-aware drop tags so WorldChestLootHelper grants the correct region sigil. */
    private static String dropTagForKind(ExplorePoint ep) {
        String region = regionNameForPoint(ep);
        String kind = ep != null ? ep.kind : null;
        if (kind == null) return "\u89e3\u8c1c\u4f4e\u7ea7" + region;
        switch (kind) {
            case "chest_luxurious":
            case "chest_remarkable":
                return "\u89e3\u8c1c\u8d85\u7ea7" + region;
            case "chest_precious":
                return "\u89e3\u8c1c\u9ad8\u7ea7" + region;
            case "chest_exquisite":
            case "chest_puzzle":
                return "\u89e3\u8c1c\u4e2d\u7ea7" + region;
            default:
                return "\u89e3\u8c1c\u4f4e\u7ea7" + region;
        }
    }

    private static String regionNameForPoint(ExplorePoint ep) {
        if (ep == null) return "\u632a\u5fb7\u5361\u83b1";
        if (ep.id >= 40000 && ep.id < 50000) return "\u987b\u5f25";
        if (ep.id >= 30000 && ep.id < 40000) return "\u7eb3\u5854";
        if (ep.id >= 20000 && ep.id < 30000) return "\u67ab\u4e39";
        if (ep.id >= 10000 && ep.id < 20000) return "\u81f3\u51ac";
        return "\u632a\u5fb7\u5361\u83b1";
    }

    private static void spawnOne(Scene scene, ExplorePoint ep) {
        Position pos = ep.pos.clone();
        Position rot = new Position(0.0f, 0.0f, 0.0f);
        int gadgetId = resolveGadgetId(ep.gadgetId);
        EntityGadget gadget = new EntityGadget(scene, gadgetId, pos, rot);
        gadget.setGroupId(SYNTH_GROUP_BASE + ep.id);
        gadget.setConfigId(ep.id);
        if (ep.pointType > 0) {
            gadget.setPointType(ep.pointType);
        }
        // Preserve the source chest type: several types share the same gadget ID.
        if (ep.kind != null && ep.kind.startsWith("chest")) {
            emu.grasscutter.scripts.data.SceneGadget meta =
                    new emu.grasscutter.scripts.data.SceneGadget();
            meta.gadget_id = gadgetId;
            meta.config_id = ep.id;
            meta.chestType =
                    emu.grasscutter.game.entity.gadget.chest.ChestTypeResolver.fromExploreKind(
                            ep.kind);
            meta.chestGrade =
                    emu.grasscutter.game.entity.gadget.chest.ChestTypeResolver.gradeFromExploreKind(
                            ep.kind);
            meta.drop_tag = dropTagForKind(ep);
            meta.rewardRegion = ep.sourceRegion;
            meta.isOneoff = true;
            gadget.setMetaGadget(meta);
        }
        // Specialty materials: force gather item, needed when GatherExcel has no row for it.
        if (ep.itemId > 0) {
            try {
                SpawnDataEntry entry = new SpawnDataEntry();
                java.lang.reflect.Field f = SpawnDataEntry.class.getDeclaredField("gatherItemId");
                f.setAccessible(true);
                f.setInt(entry, ep.itemId);
                java.lang.reflect.Field gf = SpawnDataEntry.class.getDeclaredField("gadgetId");
                gf.setAccessible(true);
                gf.setInt(entry, gadgetId);
                java.lang.reflect.Field cf = SpawnDataEntry.class.getDeclaredField("configId");
                cf.setAccessible(true);
                cf.setInt(entry, ep.id);
                java.lang.reflect.Field pf = SpawnDataEntry.class.getDeclaredField("pos");
                pf.setAccessible(true);
                pf.set(entry, pos);
                gadget.setSpawnEntry(entry);
            } catch (Throwable t) {
                Grasscutter.getLogger()
                        .debug(
                                "NodKraiExploreSpawnHelper spawnEntry itemId={} fail: {}",
                                ep.itemId,
                                t.toString());
            }
        }
        gadget.setInteractEnabled(true);
        gadget.buildContent();
        scene.addEntity(gadget);
        Grasscutter.getLogger()
                .info(
                        "NodKraiExploreSpawnHelper spawn id={} kind={} gadget={} at {},{},{}",
                        ep.id,
                        ep.kind,
                        gadgetId,
                        (int) pos.getX(),
                        (int) pos.getY(),
                        (int) pos.getZ());
    }
}
