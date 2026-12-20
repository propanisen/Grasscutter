package emu.grasscutter.game.gacha;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MasterlessStellaTest {
    @Test
    void onlyFiveStarCharactersAtC6BringOne() {
        assertEquals(1, GachaSystem.masterlessStellaFor(5, 6));
        assertEquals(0, GachaSystem.masterlessStellaFor(5, 5));
        assertEquals(0, GachaSystem.masterlessStellaFor(4, 6));
        assertEquals(0, GachaSystem.masterlessStellaFor(5, -2)); // weapon
        assertEquals(104300, GachaSystem.masterlessStellaId);
    }
}
