package emu.grasscutter.game.ability;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.binout.AbilityModifier.AbilityModifierAction;
import emu.grasscutter.game.entity.EntityClientGadget;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.entity.GameEntity;
import org.junit.jupiter.api.Test;

final class ClientObjectDeathTest {
    @Test
    void theServerNeverKillsAnObjectOfTheClientAsItAppears() throws Exception {
        var yuegui = blank(EntityClientGadget.class);
        assertTrue(AbilityManager.isClientsOwnDeath(
                action(AbilityModifierAction.Type.KillSelf), yuegui));
        assertFalse(AbilityManager.isClientsOwnDeath(
                action(AbilityModifierAction.Type.ApplyModifier), yuegui));
    }

    @Test
    void itsOwnObjectsStillEndThemselves() throws Exception {
        assertFalse(AbilityManager.isClientsOwnDeath(
                action(AbilityModifierAction.Type.KillSelf), blank(EntityGadget.class)));
    }

    private static AbilityModifierAction action(AbilityModifierAction.Type type) {
        var action = new AbilityModifierAction();
        action.type = type;
        return action;
    }

    /** Only the class matters here; the constructors want a running scene. */
    private static GameEntity blank(Class<? extends GameEntity> type) throws Exception {
        var field = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return (GameEntity) ((sun.misc.Unsafe) field.get(null)).allocateInstance(type);
    }
}
