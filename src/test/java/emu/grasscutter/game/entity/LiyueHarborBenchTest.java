package emu.grasscutter.game.entity;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LiyueHarborBenchTest {
    @Test
    void onlyTheCraftingBenchModelLosesItsOwnInteraction() {
        assertTrue(EntityGadget.isCraftingBenchModel(70130004));
        assertFalse(EntityGadget.isCraftingBenchModel(70130005));
    }
}
