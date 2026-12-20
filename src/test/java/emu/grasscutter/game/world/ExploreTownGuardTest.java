package emu.grasscutter.game.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ExploreTownGuardTest {
    @Test
    void chestsInNashaTownKeepNoGuards() {
        assertTrue(NodKraiExploreSpawnHelper.inTown(1629, 9457)); // chest by the dungeon entrance
        assertTrue(NodKraiExploreSpawnHelper.inTown(1746, 9473));
        assertFalse(NodKraiExploreSpawnHelper.inTown(1650, 9100)); // open sea to the south
    }
}
