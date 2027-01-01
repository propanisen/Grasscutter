package emu.grasscutter.game.ability.actions;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.binout.AbilityModifier.AbilityModifierAction;
import emu.grasscutter.data.common.DynamicFloat;
import emu.grasscutter.game.ability.Ability;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.entity.GameEntity;
import java.util.Arrays;

/**
 * ChangeGadgetState: an object reports its new state, such as the branch of a Withering Zone hit by
 * a Dendrogranum.
 *
 * <p>Not an {@link AbilityActionHandler} on purpose. The client decides when the action applies and
 * reports it; most of its conditions cannot be checked here, so the server never runs it by itself.
 */
public final class GadgetStateChange {
    private GadgetStateChange() {}

    public static void apply(Ability ability, AbilityModifierAction action, GameEntity target) {
        // Aimed at other objects than the reported one: which ones is not known here.
        if (action.otherTargets != null || !(target instanceof EntityGadget gadget)) return;
        int state = (int) stateOf(action).get(ability);
        if (!allowed(action, gadget.getGadgetId(), gadget.getState(), state)) return;
        Grasscutter.getLogger()
                .debug(
                        "Gadget {} (group {}, config {}) goes from state {} to {}",
                        gadget.getGadgetId(),
                        gadget.getGroupId(),
                        gadget.getConfigId(),
                        gadget.getState(),
                        state);
        gadget.updateState(state);
    }

    static DynamicFloat stateOf(AbilityModifierAction action) {
        return action.newState != null ? action.newState : action.writtenValue();
    }

    static boolean allowed(AbilityModifierAction action, int gadgetId, int current, int wanted) {
        if (wanted < 0 || wanted == current) return false;
        if (action.configIdArray != null
                && action.configIdArray.length > 0
                && Arrays.stream(action.configIdArray).noneMatch(id -> id == gadgetId)) {
            return false;
        }
        if (action.fromStates != null
                && action.fromStates.length > 0
                && Arrays.stream(action.fromStates).noneMatch(state -> state == current)) {
            return false;
        }
        return ActionKillSelf.stateAllows(action.predicates, current);
    }
}
