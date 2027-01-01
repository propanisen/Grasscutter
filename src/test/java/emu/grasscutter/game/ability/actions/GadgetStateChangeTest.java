package emu.grasscutter.game.ability.actions;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.binout.AbilityModifier.AbilityModifierAction;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class GadgetStateChangeTest {
    @Test
    void theTypeIsKnown() {
        assertEquals(
                AbilityModifierAction.Type.ChangeGadgetState,
                new Gson().fromJson("\"ChangeGadgetState\"", AbilityModifierAction.Type.class));
    }

    @Test
    void onlyTheNamedObjectInTheNamedStateChanges() {
        var action = new AbilityModifierAction();
        assertTrue(GadgetStateChange.allowed(action, 70310195, 0, 202));
        assertFalse(GadgetStateChange.allowed(action, 70310195, 202, 202));

        action.configIdArray = new int[] {70310193};
        assertFalse(GadgetStateChange.allowed(action, 70310195, 0, 202));
        assertTrue(GadgetStateChange.allowed(action, 70310193, 0, 202));

        action.predicates = List.of(Map.of("$type", "ByTargetGadgetState", "gadgetState", 201.0));
        assertFalse(GadgetStateChange.allowed(action, 70310193, 0, 202));
        assertTrue(GadgetStateChange.allowed(action, 70310193, 201, 202));
    }

    @Test
    void aStageOnlyEndsWhileItLasts() {
        var action = new AbilityModifierAction();
        action.fromStates = new int[] {1};

        assertTrue(GadgetStateChange.allowed(action, 73193013, 1, 2));
        assertFalse(GadgetStateChange.allowed(action, 73193013, 0, 2));
    }

    @Test
    void bothNamesOfTheNewStateAreRead() {
        for (String name : List.of("value", "state")) {
            var action =
                    emu.grasscutter.utils.JsonUtils.decode(
                            "{\"$type\":\"ChangeGadgetState\",\"fromStates\":[201],\"" + name + "\":203}",
                            AbilityModifierAction.class);

            assertEquals(203f, GadgetStateChange.stateOf(action).get(new it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap<>(), 0f));
            assertTrue(GadgetStateChange.allowed(action, 73193014, 201, 203));
        }
    }
}
