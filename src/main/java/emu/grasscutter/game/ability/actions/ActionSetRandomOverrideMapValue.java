package emu.grasscutter.game.ability.actions;

import com.google.protobuf.*;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.binout.AbilityModifier.AbilityModifierAction;
import emu.grasscutter.game.ability.Ability;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.net.proto.AbilityActionSetRandomOverrideMapValueOuterClass.AbilityActionSetRandomOverrideMapValue;
import java.util.concurrent.ThreadLocalRandom;

@AbilityAction(AbilityModifierAction.Type.SetRandomOverrideMapValue)
public class ActionSetRandomOverrideMapValue extends AbilityActionHandler {
    /** The client's float arithmetic sends 0.10000001 for a range of exactly 0.1. */
    private static final float TOLERANCE = 1e-4f;

    @Override
    public boolean execute(
            Ability ability,
            AbilityModifierAction action,
            ByteString abilityData,
            GameEntity target) {
        // Without a payload the action was started here, for example as an object appears: there is
        // no roll of the client to take over, so the server rolls.
        if (abilityData.isEmpty() && action.valueRangeMin != null && action.valueRangeMax != null) {
            ability
                    .getAbilitySpecials()
                    .put(
                            action.overrideMapKey,
                            roll(action.valueRangeMin.get(ability), action.valueRangeMax.get(ability)));
            return true;
        }

        AbilityActionSetRandomOverrideMapValue valueProto;
        try {
            valueProto = AbilityActionSetRandomOverrideMapValue.parseFrom(abilityData);
        } catch (InvalidProtocolBufferException e) {
            return false;
        }

        float value = valueProto.getRandomValue();
        if (!isWithinRange(ability, action, value)) {
            Grasscutter.getLogger()
                    .warn(
                            "Tried setting value out of range: {} inside [{}, {}]",
                            value,
                            action.valueRangeMin.get(ability),
                            action.valueRangeMax.get(ability));
            return true;
        }

        ability.getAbilitySpecials().put(action.overrideMapKey, value);

        return true;
    }

    static float roll(float min, float max) {
        return min + ThreadLocalRandom.current().nextFloat() * (max - min);
    }

    /**
     * Checks the client's roll against the bounds the ability declares.
     *
     * <p>Plenty of abilities -- Animal_Fox_Random among them -- declare no bounds at all, which
     * leaves both ranges null. A missing bound means "unconstrained", so the roll is accepted. It
     * must never be read as zero: that would reject every non-zero roll and leave the entity
     * without its random value, which is the same visible bug without the stack trace.
     */
    static boolean isWithinRange(Ability ability, AbilityModifierAction action, float value) {
        if (action.valueRangeMin == null || action.valueRangeMax == null) {
            return true;
        }

        return isWithinRange(
                value, action.valueRangeMin.get(ability), action.valueRangeMax.get(ability));
    }

    static boolean isWithinRange(float value, float min, float max) {
        return value >= min - TOLERANCE && value <= max + TOLERANCE;
    }
}
