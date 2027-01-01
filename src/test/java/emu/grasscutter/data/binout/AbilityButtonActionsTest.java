package emu.grasscutter.data.binout;

import static org.junit.jupiter.api.Assertions.assertEquals;

import emu.grasscutter.data.binout.AbilityModifier.AbilityModifierAction.Type;
import emu.grasscutter.utils.JsonUtils;
import org.junit.jupiter.api.Test;

/** The numbers the 7.3 client reports when a player presses the button of an object. */
class AbilityButtonActionsTest {
    @Test
    void countsTheActionsOnFromTheButton() {
        var ability =
                JsonUtils.decode(
                        """
                        {"abilityName": "Button", "abilityMixins": [
                          {"$type": "AttachToGadgetStateMixin", "modifierName": "A"},
                          {"$type": "AttachToGadgetStateMixin", "modifierName": "B"},
                          {"$type": "AttachToGadgetStateMixin", "modifierName": "C"},
                          {"$type": "WidgetMpSupportMixin", "succActions": [
                            {"$type": "ChangeGadgetState", "value": 201},
                            {"$type": "ServerLuaCall", "funcName": "SLC_Start"}]}]}
                        """,
                        AbilityData.class);
        ability.initialize();

        assertEquals(Type.ChangeGadgetState, ability.localIdToAction.get(32794).type);
        assertEquals(Type.ServerLuaCall, ability.localIdToAction.get(65562).type);
        assertEquals(2, ability.localIdToAction.size());
    }

    /** The stages of a training device of 7.3, whose data has other names for the same fields. */
    @Test
    void readsTheNamesOfTheNewestData() {
        var ability =
                JsonUtils.decode(
                        """
                        {"abilityName": "Device", "modifiers": {"Stage_01": {
                          "NDJFACCPAGC": [{"$type": "ServerLuaCall", "funcName": "SLC_Start"}],
                          "MMEPDPBJHMB": [{"$type": "DIECJHJAMLF",
                            "MKAKLFHKJHI": [{"$type": "ByTargetGlobalValue", "key": "Hits"}],
                            "successActions": [{"$type": "HealHP"}],
                            "ONAJJJKDOOF": [{"$type": "ChangeGadgetState",
                                             "PLNNNJAHCBP": [1], "value": 2}]}]}}}
                        """,
                        AbilityData.class);

        var stage = ability.modifiers.get("Stage_01");
        assertEquals(Type.ServerLuaCall, stage.onAdded[0].type);
        var choice = stage.onRemoved[0];
        assertEquals(Type.Predicated, choice.type);
        assertEquals("Hits", choice.targetPredicates.get(0).get("key"));
        assertEquals(1, choice.failActions[0].fromStates[0]);
    }
}
