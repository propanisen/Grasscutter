package emu.grasscutter.game.ability.actions;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

final class ActionSetRandomOverrideMapValueTest {
    @Test
    void theServersOwnRollStaysInsideTheRange() {
        for (int i = 0; i < 1000; i++) {
            float value = ActionSetRandomOverrideMapValue.roll(0.2f, 0.25f);
            assertTrue(value >= 0.2f && value <= 0.25f, () -> "rolled " + value);
        }
        assertEquals(0.15f, ActionSetRandomOverrideMapValue.roll(0.15f, 0.15f));
    }

    @Test
    void aRoundingErrorOfTheClientIsNoViolation() {
        assertTrue(ActionSetRandomOverrideMapValue.isWithinRange(0.10000001f, 0.1f, 0.1f));
        assertTrue(ActionSetRandomOverrideMapValue.isWithinRange(0.099999994f, 0.1f, 0.1f));
        assertFalse(ActionSetRandomOverrideMapValue.isWithinRange(0f, 0.1f, 0.1f));
        assertFalse(ActionSetRandomOverrideMapValue.isWithinRange(0.2f, 0.1f, 0.1f));
    }
}
