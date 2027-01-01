package emu.grasscutter.game.ability.actions;

import com.google.protobuf.ByteString;
import emu.grasscutter.data.binout.AbilityModifier.AbilityModifierAction;
import emu.grasscutter.game.ability.Ability;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.world.Scene;
import java.util.List;

/**
 * Removes a gadget an ability asked to be rid of.
 *
 * <p>Deliberately narrow: only gadgets the caster itself summoned. The action names its target by
 * config id alone, and the same id can stand in the scene for reasons that have nothing to do with
 * this ability - scene furniture, another player's summon - so anything without a matching owner is
 * left where it is. That keeps a summon disappearing on cue from ever meaning the scene loses
 * something it needed.
 */
@AbilityAction({AbilityModifierAction.Type.KillGadget, AbilityModifierAction.Type.KillServerGadget})
public final class ActionKillGadget extends AbilityActionHandler {

    @Override
    public boolean execute(
            Ability ability,
            AbilityModifierAction action,
            ByteString abilityData,
            GameEntity target) {
        var owner = ability != null ? ability.getOwner() : null;
        return owner != null && target != null && removeSummoned(owner, target.getScene(), action);
    }

    /**
     * The client cannot report what an object does as it dies, because by then the scene no longer
     * has it: the frog bombs of a training device stayed after the device was broken.
     */
    public static void onDeath(GameEntity dead) {
        for (var ability : List.copyOf(dead.getInstancedAbilities())) {
            if (ability == null || ability.getData() == null || ability.getData().onKill == null)
                continue;
            for (var action : ability.getData().onKill)
                if (action.type == AbilityModifierAction.Type.KillServerGadget)
                    removeSummoned(dead, dead.getScene(), action);
        }
    }

    private static boolean removeSummoned(
            GameEntity owner, Scene scene, AbilityModifierAction action) {
        var configId = action.gadgetInfo != null ? action.gadgetInfo.configID : 0;
        // "Only the oldest ones" is not known here.
        if (configId == 0 || scene == null || action.gadgetInfo.topLimit > 0) return false;

        // Collected before removing: killEntity edits the same map this walks.
        var doomed =
                scene.getEntities().values().stream()
                        .filter(entity ->
                                entity instanceof EntityGadget gadget
                                        && gadget.getGadgetId() == configId
                                        && gadget.getOwner() == owner)
                        .toList();

        doomed.forEach(scene::killEntity);
        return true;
    }
}
