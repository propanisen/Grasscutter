package emu.grasscutter.game.beyond;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

final class WonderlandTimeTest {
    @Test
    void theTimeOfTheLevelReplacesTheHourButNotTheDay() {
        assertEquals(3 * 1440 + 18 * 60 + 30, WonderlandLogic.atHours(3 * 1440 + 125, 18.5f));
        assertEquals(3 * 1440, WonderlandLogic.atHours(3 * 1440 + 1439, 0));
    }
}
