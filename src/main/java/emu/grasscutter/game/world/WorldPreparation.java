package emu.grasscutter.game.world;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.scripts.SceneGroupGrids;
import emu.grasscutter.scripts.ScriptLoader;
import emu.grasscutter.scripts.data.SceneMeta;

/**
 * Reads what the open world needs while the server waits for its first player. Otherwise the first
 * login after a start does it, and chests, NPCs and enemies are missing until it is done.
 */
public final class WorldPreparation {
    private static final int TEYVAT_SCENE_ID = 3;

    private WorldPreparation() {}

    /** Runs beside the server; a player who logs in earlier waits only for the remaining part. */
    public static void start() {
        var thread = new Thread(WorldPreparation::run, "world-preparation");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    static void run() {
        long start = System.nanoTime();
        step("grids", () -> {
            // Its own copy: working out the grids can load every group, which is too much to keep.
            var meta = SceneMeta.of(TEYVAT_SCENE_ID);
            if (meta != null) SceneGroupGrids.get(TEYVAT_SCENE_ID, meta, true);
        });
        step("blocks", () -> {
            var meta = ScriptLoader.getSceneMeta(TEYVAT_SCENE_ID);
            if (meta == null) return;
            for (var block : meta.blocks.values()) block.load(TEYVAT_SCENE_ID, meta.context);
        });
        step("bounties", InvestigationSpawnHelper::ensureIndex);
        step("bosses", WorldBossSpawnHelper::ensureIndexBuilt);
        step("explore points", NodKraiExploreSpawnHelper::ensureLoaded);
        Grasscutter.getLogger()
                .info("The open world is ready ({} s).", (System.nanoTime() - start) / 1_000_000_000);
    }

    /** Whatever fails here is read again by the first login, as before. */
    private static void step(String name, Runnable work) {
        try {
            work.run();
        } catch (Exception | LinkageError exception) {
            Grasscutter.getLogger().warn("Preparing the open world: {} failed.", name, exception);
        }
    }
}
