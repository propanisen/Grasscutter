package emu.grasscutter.game.world;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class SceneFallbackSpawnTest {
    @Test
    void waitsWhileTheScriptsAreStillLoading() {
        assertFalse(Scene.usesFallbackSpawns(false, false));
    }

    @Test
    void fillsScenesWithoutScripts() {
        assertTrue(Scene.usesFallbackSpawns(true, false));
    }

    @Test
    void neverRunsNextToTheScriptGroups() {
        assertFalse(Scene.usesFallbackSpawns(true, true));
        // init() publishes isInit first, so a tick can see this for a moment.
        assertFalse(Scene.usesFallbackSpawns(false, true));
    }

    /** The tick must read "settled" before "ready", or a finishing init looks like no scripts. */
    @Test
    void tickReadsTheSettledStateFirst() throws Exception {
        var source =
                Files.readString(Path.of("src/main/java/emu/grasscutter/game/world/Scene.java"));
        int settled = source.indexOf("scriptsSettled = this.getScriptManager().isInitAttempted()");
        int ready = source.indexOf("scriptsReady = this.getScriptManager().isInit()");
        assertTrue(settled > 0 && ready > settled);
        assertEquals(1, source.split("this\\.checkSpawns\\(\\)", -1).length - 1);
    }
}
