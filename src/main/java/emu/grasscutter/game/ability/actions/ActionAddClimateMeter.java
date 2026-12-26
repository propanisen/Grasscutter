package emu.grasscutter.game.ability.actions;

import com.google.protobuf.ByteString;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.binout.AbilityModifier.AbilityModifierAction;
import emu.grasscutter.game.ability.Ability;
import emu.grasscutter.game.entity.EntityAvatar;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.player.SheerCold;

/** A torch, a campfire or a waypoint near the character warms it up. */
@AbilityAction(AbilityModifierAction.Type.AddClimateMeter)
public final class ActionAddClimateMeter extends AbilityActionHandler {
    @Override
    public boolean execute(
            Ability ability, AbilityModifierAction action, ByteString data, GameEntity target) {
        if (!(target instanceof EntityAvatar avatar)) return false;
        Grasscutter.getLogger()
                .debug(
                        "[SheerCold] {} from ability {} of entity {}",
                        action.writtenValue().get(ability),
                        ability.getData().abilityName,
                        ability.getOwner().getId());
        SheerCold.onClientMeter(avatar.getPlayer(), action.writtenValue().get(ability));
        return true;
    }
}
