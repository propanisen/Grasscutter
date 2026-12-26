package emu.grasscutter.scripts;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.world.GridPosition;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class SceneGroupGridsTest {
    @Test
    void gridPositionsSpreadOverTheHashTable() {
        var hashes = new HashSet<Integer>();
        for (int x = -100; x < 100; x++) {
            for (int z = -100; z < 100; z++) hashes.add(new GridPosition(x, z, 20).hashCode());
        }
        assertTrue(hashes.size() > 5000, "only " + hashes.size() + " hashes for 40000 positions");
        assertEquals(new GridPosition(-3, 7, 20).hashCode(), new GridPosition(-3, 7, 20).hashCode());
    }

    @Test
    void theSavedFileIsOutdatedOnceAScriptIsNewer(@TempDir Path dir) throws Exception {
        var scripts = Files.createDirectory(dir.resolve("3"));
        var script = Files.writeString(scripts.resolve("scene3_group1.lua"), "");
        var saved = Files.writeString(dir.resolve("scene3_grid.json"), "[]");
        age(script, 1000);
        age(scripts, 1000);
        age(saved, 2000);
        assertFalse(SceneGroupGrids.isOlderThanScripts(saved, scripts));

        age(script, 3000);
        assertTrue(SceneGroupGrids.isOlderThanScripts(saved, scripts));

        age(script, 1000);
        age(scripts, 3000); // a script was added or removed
        assertTrue(SceneGroupGrids.isOlderThanScripts(saved, scripts));
        assertFalse(SceneGroupGrids.isOlderThanScripts(saved, dir.resolve("missing")));
    }

    private static void age(Path path, long seconds) throws Exception {
        Files.setLastModifiedTime(path, FileTime.fromMillis(seconds * 1000));
    }
}
