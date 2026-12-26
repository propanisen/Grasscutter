package emu.grasscutter.scripts;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.server.Grid;
import emu.grasscutter.game.world.GridPosition;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.scripts.data.SceneMeta;
import emu.grasscutter.utils.FileUtils;
import emu.grasscutter.utils.JsonUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which script groups lie near which part of a scene.
 *
 * <p>Working this out means running every group script of the scene once, so the result is kept in
 * {@code cache/}. It is worked out again when the scripts are newer than the saved file: groups the
 * file does not know never load, however close the player stands.
 */
public final class SceneGroupGrids {
    private static final Map<Integer, List<Grid>> LOADED = new ConcurrentHashMap<>();
    private static final Map<Integer, Object> LOCKS = new ConcurrentHashMap<>();

    private SceneGroupGrids() {}

    /**
     * @param meta The scene to read the groups from, if they have to be read.
     * @param useDisk False when a plugin replaced the scene, whose grids are not those of the
     *     scripts on disk.
     */
    public static List<Grid> get(int sceneId, SceneMeta meta, boolean useDisk) {
        var loaded = LOADED.get(sceneId);
        if (loaded != null) return loaded;

        // One thread works it out; a player who logs in meanwhile waits for that result.
        synchronized (LOCKS.computeIfAbsent(sceneId, id -> new Object())) {
            loaded = LOADED.get(sceneId);
            if (loaded != null) return loaded;

            var path = FileUtils.getCachePath("scene" + sceneId + "_grid.json");
            if (useDisk && !Grasscutter.config.server.game.cacheSceneEntitiesEveryRun) {
                loaded = read(sceneId, path);
            }
            if (loaded == null) {
                loaded = build(sceneId, meta);
                if (useDisk) write(sceneId, path, loaded);
            }
            LOADED.put(sceneId, loaded);
            return loaded;
        }
    }

    private static List<Grid> read(int sceneId, Path path) {
        if (!Files.isRegularFile(path)) return null;
        try {
            if (isOlderThanScripts(path, FileUtils.getScriptPath("Scene/" + sceneId))) {
                Grasscutter.getLogger()
                        .info("The scripts of scene {} changed; preparing it again.", sceneId);
                return null;
            }
            return JsonUtils.loadToList(path, Grid.class);
        } catch (IOException | RuntimeException exception) {
            Grasscutter.getLogger()
                    .warn("Scene {} grid file is unreadable; preparing it again.", sceneId, exception);
            return null;
        }
    }

    /** Whether a script was added, removed or changed after the file was written. */
    static boolean isOlderThanScripts(Path file, Path scripts) throws IOException {
        if (!Files.isDirectory(scripts)) return false;
        FileTime saved = Files.getLastModifiedTime(file);
        if (Files.getLastModifiedTime(scripts).compareTo(saved) > 0) return true;
        try (var entries = Files.newDirectoryStream(scripts)) {
            for (var entry : entries) {
                if (Files.getLastModifiedTime(entry).compareTo(saved) > 0) return true;
            }
        }
        return false;
    }

    private static void write(int sceneId, Path path, List<Grid> grids) {
        try {
            Files.createDirectories(path.getParent());
            // A half-written file would hide groups on every later start.
            var part = path.resolveSibling(path.getFileName() + ".part");
            Files.writeString(part, JsonUtils.encode(grids));
            Files.move(part, path, StandardCopyOption.REPLACE_EXISTING);
            Grasscutter.getLogger().info("Scene {} saved grid file.", sceneId);
        } catch (IOException | RuntimeException exception) {
            Grasscutter.getLogger()
                    .error("Scene {} unable to save grid file.", sceneId, exception);
        }
    }

    private static List<Grid> build(int sceneId, SceneMeta meta) {
        List<Map<GridPosition, Set<Integer>>> groupPositions = new ArrayList<>();
        for (int i = 0; i < 6; i++) groupPositions.add(new HashMap<>());

        var visionOptions = Grasscutter.config.server.game.visionOptions;
        meta.blocks
                .values()
                .forEach(block -> {
                    block.load(sceneId, meta.context);
                    block.groups.values().stream()
                            .filter(g -> !g.dynamic_load)
                            .forEach(group -> {
                                group.load(sceneId);

                                // Add all entities here
                                Set<Integer> vision_levels = new HashSet<>();

                                if (group.monsters != null) {
                                    group.monsters
                                            .values()
                                            .forEach(m -> {
                                                addGridPositionToMap(
                                                        groupPositions.get(m.vision_level),
                                                        group.id,
                                                        m.vision_level,
                                                        m.pos);
                                                vision_levels.add(m.vision_level);
                                            });
                                } else {
                                    Grasscutter.getLogger()
                                            .error(
                                                    "group.monsters null for group {}",
                                                    group.id);
                                }
                                if (group.gadgets != null) {
                                    group.gadgets
                                            .values()
                                            .forEach(g -> {
                                                int vision_level =
                                                        Math.max(
                                                                getGadgetVisionLevel(
                                                                        g.gadget_id),
                                                                g.vision_level);
                                                addGridPositionToMap(
                                                        groupPositions.get(vision_level),
                                                        group.id,
                                                        vision_level,
                                                        g.pos);
                                                vision_levels.add(vision_level);
                                            });
                                } else {
                                    Grasscutter.getLogger()
                                            .error("group.gadgets null for group {}", group.id);
                                }

                                if (group.npcs != null) {
                                    group.npcs
                                            .values()
                                            .forEach(n ->
                                                    addGridPositionToMap(
                                                            groupPositions.get(n.vision_level),
                                                            group.id,
                                                            n.vision_level,
                                                            n.pos));
                                } else {
                                    Grasscutter.getLogger()
                                            .error("group.npcs null for group {}", group.id);
                                }

                                if (group.regions != null) {
                                    group.regions
                                            .values()
                                            .forEach(r ->
                                                    addGridPositionToMap(
                                                            groupPositions.get(0),
                                                            group.id,
                                                            0,
                                                            r.pos));
                                } else {
                                    Grasscutter.getLogger()
                                            .error("group.regions null for group {}", group.id);
                                }

                                if (group.garbages != null && group.garbages.gadgets != null)
                                    group.garbages.gadgets.forEach(g ->
                                            addGridPositionToMap(
                                                    groupPositions.get(g.vision_level),
                                                    group.id,
                                                    g.vision_level,
                                                    g.pos));

                                int max_vision_level = -1;
                                if (!vision_levels.isEmpty()) {
                                    for (int vision_level : vision_levels) {
                                        if (max_vision_level == -1
                                                || visionOptions[max_vision_level].visionRange
                                                        < visionOptions[vision_level]
                                                                .visionRange)
                                            max_vision_level = vision_level;
                                    }
                                }
                                if (max_vision_level == -1) max_vision_level = 0;

                                addGridPositionToMap(
                                        groupPositions.get(max_vision_level),
                                        group.id,
                                        max_vision_level,
                                        group.pos);
                            });
                });

        var groupGrids = new ArrayList<Grid>();
        for (int i = 0; i < 6; i++) {
            groupGrids.add(new Grid());
            groupGrids.get(i).grid = groupPositions.get(i);
        }
        return groupGrids;
    }

    private static void addGridPositionToMap(
            Map<GridPosition, Set<Integer>> map, int groupId, int visionLevel, Position position) {
        int width = Grasscutter.getConfig().server.game.visionOptions[visionLevel].gridWidth;
        map.computeIfAbsent(new GridPosition(position, width), key -> new HashSet<>()).add(groupId);
    }

    private static int getGadgetVisionLevel(int gadgetId) {
        var gadget = GameData.getGadgetDataMap().get(gadgetId);
        if (gadget == null || gadget.getVisionLevel() == null) return 0;

        var visionOptions = Grasscutter.getConfig().server.game.visionOptions;
        for (int i = 0; i < visionOptions.length; i++) {
            if (visionOptions[i].name.equals(gadget.getVisionLevel())) return i;
        }
        return 0;
    }
}
