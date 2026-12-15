package emu.grasscutter.game.player;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.junit.jupiter.api.Test;

class WorldLevelAscensionTest {
    @Test
    void theRankAloneGivesTheWorldLevelsOfTheGuide() {
        assertEquals(0, WorldLevelAscension.byRank(19));
        assertEquals(1, WorldLevelAscension.byRank(20));
        assertEquals(3, WorldLevelAscension.byRank(30));
        assertEquals(9, WorldLevelAscension.byRank(60));
    }

    @Test
    void withoutTheFirstAscensionQuestWorldLevelOneIsTheLimit() {
        // Rank 30 without quest 25001: World Level 1, not 3.
        assertEquals(1, WorldLevelAscension.allowed(30, id -> false));
        // With 25001 done, rank 30 gives 3; rank 35 still needs 25005.
        var first = Set.of(2500102);
        assertEquals(3, WorldLevelAscension.allowed(30, first::contains));
        assertEquals(3, WorldLevelAscension.allowed(35, first::contains));
        assertEquals(4, WorldLevelAscension.allowed(35, Set.of(2500102, 2500502)::contains));
    }

    @Test
    void aLoweredWorldLevelStaysUntilAHigherOneIsUnlocked() {
        // An old save at World Level 3 that may only have 1.
        assertEquals(1, WorldLevelAscension.next(3, -1, 1));
        // Lowered to 2 by the player, 3 still allowed: stays at 2.
        assertEquals(2, WorldLevelAscension.next(2, 3, 3));
        // The next rank unlocks 4: up to 4.
        assertEquals(4, WorldLevelAscension.next(2, 3, 4));
        // Nothing new: the current level stays.
        assertEquals(3, WorldLevelAscension.next(3, 3, 3));
    }

    @Test
    void theMenuLowersByOneAndBringsItBack() {
        assertTrue(WorldLevelAscension.mayAdjust(6, 5, 6));
        assertTrue(WorldLevelAscension.mayAdjust(5, 6, 6));
        assertFalse(WorldLevelAscension.mayAdjust(5, 4, 6));
        assertFalse(WorldLevelAscension.mayAdjust(6, 7, 6));
        assertFalse(WorldLevelAscension.mayAdjust(6, 6, 6));
        assertFalse(WorldLevelAscension.mayAdjust(0, -1, 0));
    }
}
