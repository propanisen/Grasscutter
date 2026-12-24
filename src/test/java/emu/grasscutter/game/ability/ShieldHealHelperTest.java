package emu.grasscutter.game.ability;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.net.proto.AttackResultOuterClass.AttackResult;
import org.junit.jupiter.api.Test;

final class ShieldHealHelperTest {
    private static final float[] PARAMS = {0.4f, 0.08f};
    private static final String SHIELD = "UNIQUE_Zhongli_RockShield_Heal";

    @Test
    void givesBackFortyPercentOfTheDamage() {
        assertEquals(623.56f, ShieldHealHelper.healAmount(1558.9f, 14695f, PARAMS), 0.01f);
    }

    @Test
    void oneHitHealsAtMostEightPercentOfMaxHp() {
        assertEquals(1175.6f, ShieldHealHelper.healAmount(100_000f, 14695f, PARAMS), 0.01f);
    }

    @Test
    void onlyThePartTheShieldTookCounts() {
        // Values of real hits: fully taken, the one that broke the shield, and one without shield.
        assertEquals(4330.318f, absorbed(4330.318f, 0f), 0.01f);
        assertEquals(2881.753f, absorbed(4330.318f, 1448.565f), 0.01f);
        assertEquals(0f, absorbed(4330.318f, 4330.318f));
    }

    private static float absorbed(float whole, float damage) {
        return ShieldHealHelper.absorbed(
                AttackResult.newBuilder().setDamageShield(whole).setDamage(damage).build());
    }

    @Test
    void onlyTheHealingShieldCounts() {
        var helper = new ShieldHealHelper();
        helper.onModifierAdded(1, 15, "UNIQUE_Zhongli_RockShield_NoHeal");
        helper.onModifierAdded(1, 16, null);
        assertFalse(helper.isActive());
        helper.onModifierAdded(1, 15, SHIELD);
        assertTrue(helper.isActive());
    }

    @Test
    void endsWithItsOwnModifierOnly() {
        var helper = new ShieldHealHelper();
        helper.onModifierAdded(1, 15, SHIELD);
        helper.onModifierRemoved(1, 14);
        helper.onModifierRemoved(2, 15);
        assertTrue(helper.isActive());
        helper.onModifierRemoved(1, 15);
        assertFalse(helper.isActive());
    }
}
