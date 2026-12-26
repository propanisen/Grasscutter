package emu.grasscutter.game.world;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ScriptedPointsTest {
    @Test
    void aMapPointAFewMetresOffIsTheSamePlace() {
        var chest = new Position(100, 200, 100);
        assertTrue(ScriptedPoints.isSamePlace(chest, new Position(102, 201, 103)));
        assertFalse(ScriptedPoints.isSamePlace(chest, new Position(106, 200, 100)));
        // The same place on another floor is another chest.
        assertFalse(ScriptedPoints.isSamePlace(chest, new Position(100, 220, 100)));
    }
}
