package emu.grasscutter.scripts;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;

/** Builds a small {@link SceneScriptIndex} for tests in other packages. */
public final class SceneScriptIndexTestAccess {
    private SceneScriptIndexTestAccess() {}

    /** Scenes 3 and 20100 have blocks; groups 133002202 and 220100001 have scripts. */
    public static SceneScriptIndex index() {
        var scenes = new IntOpenHashSet();
        var groups = new IntOpenHashSet();
        for (var name :
                new String[] {
                    "scene3_block3001.lua",
                    "scene20100_block20100.lua",
                    "scene3_group133002202.lua",
                    "scene20100_group220100001.lua",
                    "scene20180.lua",
                    "scene20180_dummy_points.lua"
                }) {
            SceneScriptIndex.add(name, scenes, groups);
        }
        return new SceneScriptIndex(scenes, groups);
    }

    /** Scans a test scene folder (laid out like {@code resources/Scripts/Scene}). */
    public static SceneScriptIndex scan(java.nio.file.Path sceneRoot) {
        return SceneScriptIndex.scan(sceneRoot);
    }

    /** Lets made-up test scenes count as scenes with block scripts. */
    public static void allowScenes(int... sceneIds) {
        var scenes = new IntOpenHashSet(sceneIds);
        SceneScriptIndex.use(new SceneScriptIndex(scenes, new IntOpenHashSet()));
    }

    /** Goes back to scanning the real script folder on next use. */
    public static void reset() {
        SceneScriptIndex.use(null);
    }
}
