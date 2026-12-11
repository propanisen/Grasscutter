package emu.grasscutter.scripts;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SceneScriptIndexTest {
    @Test
    void scansBlocksAndGroups(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("3"));
        Files.createDirectories(root.resolve("20180"));
        Files.writeString(root.resolve("3/scene3_block3001.lua"), "");
        Files.writeString(root.resolve("3/scene3_group133002202.lua"), "");
        Files.writeString(root.resolve("20180/scene20180.lua"), "");

        var index = SceneScriptIndex.scan(root);

        assertTrue(index.hasBlocks(3));
        assertFalse(index.hasBlocks(20180));
        assertTrue(index.hasGroup(133002202));
        assertFalse(index.hasGroup(133302739));
    }

    @Test
    void fallbackDomainsCanBePlayedWithoutBlocks() {
        var index = SceneScriptIndexTestAccess.index();
        assertTrue(index.canPlayScene(40774)); // stand-in domain, no block script
        assertFalse(index.canPlayScene(20180));
        assertTrue(index.canPlayScene(20100));
    }

    @Test
    void missingFolderGivesAnEmptyIndex(@TempDir Path root) {
        var index = SceneScriptIndex.scan(root.resolve("absent"));
        assertFalse(index.hasBlocks(3));
    }
}
