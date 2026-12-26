package emu.grasscutter.game.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import emu.grasscutter.data.binout.AbilityMixinData;
import emu.grasscutter.data.binout.AbilityModifier.AbilityModifierAction;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** One tick of each change-Frigid mixin shape found in ConfigAbility_Scene_V7_0_Frigid. */
class SnezhnayaFrigidStateTest {

    @Test
    void coldTicksSpendWarmthBeforeBuildingFrigid() {
        var state = new SnezhnayaFrigid.State();
        assertEquals(SnezhnayaFrigid.MAX_ENERGY, state.getEnergy());

        // SnezhnayaFrigid_FrigidDoTick_Lv1: speed 1, no priority.
        assertTrue(state.apply(1, null, null, false, 0));
        assertEquals(SnezhnayaFrigid.MAX_ENERGY - 1, state.getEnergy());
        assertEquals(0, state.getFrigid());

        state.energy = 2;
        // SnezhnayaFrigid_FrigidDoTick_Lv2: speed 3 - two from warmth, the third becomes Frigid.
        assertTrue(state.apply(3, null, "Level_1", false, 2000));
        assertEquals(0, state.getEnergy());
        assertEquals(1, state.getFrigid());
    }

    @Test
    void frigidIsCappedAtTheMeterMaximum() {
        var state = new SnezhnayaFrigid.State();
        state.energy = 0;
        // SnezhnayaFrigid_FrigidDoTick_Lv3: speed 200 at Level_5.
        state.apply(200, null, "Level_5", false, 0);
        assertEquals(SnezhnayaFrigid.MAX_FRIGID, state.getFrigid());
    }

    @Test
    void warmthAndClearsLowerFrigidWithoutTouchingWarmth() {
        var state = new SnezhnayaFrigid.State();
        state.energy = 100;
        state.frigid = 60;

        // SnezhnayaFrigid_WarmArea: speed -25 at Level_5.
        state.apply(-25, null, "Level_5", false, 0);
        assertEquals(35, state.getFrigid());
        assertEquals(100, state.getEnergy());

        // SnezhnayaFrigid_Basic_Team_Clear: speed -999, Level_5, frigidOnly.
        state.apply(-999, null, "Level_5", true, 2000);
        assertEquals(0, state.getFrigid());
        assertEquals(100, state.getEnergy());
    }

    @Test
    void addTopsUpWarmthAndSetWritesTheFlaggedValue() {
        var state = new SnezhnayaFrigid.State();
        state.energy = 30;
        // SnezhnayaFrigid_WarmSearch_CrystalBuff_Func: speed 5, costType Add.
        state.apply(5, "Add", "Level_5", false, 0);
        assertEquals(35, state.getEnergy());

        state.frigid = 40;
        // ClearSnezhnayaEnergy: costType Set, speed unset (0), frigidOnly.
        state.apply(0, "Set", "Level_3", true, 5000);
        assertEquals(0, state.getFrigid());
        assertEquals(35, state.getEnergy());
    }

    @Test
    void aHigherPriorityTickHoldsOffLowerOnesUntilItLapses() {
        var state = new SnezhnayaFrigid.State();
        state.energy = 0;
        state.frigid = 50;

        state.apply(-25, null, "Level_5", false, 1000); // warm area
        assertFalse(state.apply(1, null, null, false, 1500), "the base cold tick is overridden");
        assertEquals(25, state.getFrigid());

        // Once the warm ticks stop, the cold tick applies again.
        assertTrue(state.apply(1, null, null, false, 3000));
        assertEquals(26, state.getFrigid());
    }

    @Test
    void priorityLevelsParse() {
        assertEquals(5, SnezhnayaFrigid.priorityLevel("Level_5"));
        assertEquals(0, SnezhnayaFrigid.priorityLevel(null));
        assertEquals(0, SnezhnayaFrigid.priorityLevel("High"));
    }

    @Test
    void aShiftedModifierNumberStillNamesTheColdTick() {
        var tick = new AbilityMixinData();
        tick.type = AbilityMixinData.Type.KOANNHKDPII;
        var other = new AbilityMixinData();
        // The pack's id of FrigidDoTick_Lv1: modifier 21, mixin 31. The 7.3 client says modifier 23.
        var mixins = Map.of(16044, tick, 16556, other);
        assertSame(tick, SnezhnayaFrigid.mixinFor(mixins, 16044));
        assertSame(tick, SnezhnayaFrigid.mixinFor(mixins, 16060));
        // Mixin 32 is not a change-Frigid mixin, and nothing is numbered 30.
        assertNull(SnezhnayaFrigid.mixinFor(mixins, 16572));
        assertNull(SnezhnayaFrigid.mixinFor(mixins, 15548));
    }

    @Test
    void aFullGaugeLosesHealthThoughThePackHasAnotherActionUnderTheClientsId() {
        var loseHp = new AbilityModifierAction();
        loseHp.type = AbilityModifierAction.Type.LoseHP;
        var talk = new AbilityModifierAction();
        talk.type = AbilityModifierAction.Type.SetGlobalValueV2;
        // SnezhnayaFrigid_LoseHp is modifier 26 in the pack and 28 in the client, where the pack
        // has SnezhnayaFrigid_TalkState.
        var actions = Map.of(101075, loseHp, 101091, talk);
        assertSame(loseHp, SnezhnayaFrigid.loseHpAction(actions, 101091, 2));
        assertNull(SnezhnayaFrigid.loseHpAction(actions, 101107, 2));
    }

    @Test
    void newWarmthClearsTheFrigid() {
        var state = new SnezhnayaFrigid.State();
        state.energy = 0;
        state.frigid = SnezhnayaFrigid.MAX_FRIGID;
        state.apply(5, "Add", "Level_5", false, 0);
        assertEquals(5, state.getEnergy());
        assertEquals(0, state.getFrigid());
    }
}
