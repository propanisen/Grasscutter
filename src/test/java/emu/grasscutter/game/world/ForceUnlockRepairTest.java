package emu.grasscutter.game.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ForceUnlockRepairTest {
    @Test
    void tableNamesTheStormterrorWindCurrent() {
        var lair =
                ForceUnlockRepair.entries().stream()
                        .filter(e -> e.groupId == 133001117)
                        .findFirst()
                        .orElseThrow();
        assertEquals(3, lair.sceneId);
        assertEquals("key", lair.variable);
        assertEquals(3, lair.value);
        assertEquals(37, lair.force);
    }

    @Test
    void onlyTheSolvedValueCounts() {
        var entry = ForceUnlockRepair.entries().get(0);
        var group = new SceneGroupInstance();
        assertFalse(ForceUnlockRepair.unlockedBy(entry, group));
        group.getCachedVariables().put("key", 2);
        assertFalse(ForceUnlockRepair.unlockedBy(entry, group));
        group.getCachedVariables().put("key", 3);
        assertTrue(ForceUnlockRepair.unlockedBy(entry, group));
        assertFalse(ForceUnlockRepair.unlockedBy(entry, null));
    }
}
