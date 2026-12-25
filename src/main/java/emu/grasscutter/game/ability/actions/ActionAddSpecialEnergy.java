/*
 * Decompiled with CFR 0.152.
 */
package emu.grasscutter.game.ability.actions;

import com.google.protobuf.ByteString;
import emu.grasscutter.data.binout.AbilityModifier;
import emu.grasscutter.game.ability.Ability;
import emu.grasscutter.game.ability.MavuikaSpiritHelper;
import emu.grasscutter.game.ability.NyxHelper;
import emu.grasscutter.game.ability.SpecialEnergyBarHelper;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.props.FightProperty;
import emu.grasscutter.server.packet.send.PacketServerGlobalValueChangeNotify;
import it.unimi.dsi.fastutil.objects.Object2FloatOpenHashMap;
import java.util.Map;

@AbilityAction(value = AbilityModifier.AbilityModifierAction.Type.AddSpecialEnergy)
public final class ActionAddSpecialEnergy extends AbilityActionHandler {
    private static final String BURST_ENERGY_KEY = "_ABILITY_Mavuika_BurstEnergy";

    @Override
    public boolean execute(
            Ability ability,
            AbilityModifier.AbilityModifierAction abilityModifierAction,
            ByteString byteString,
            GameEntity gameEntity) {
        GameEntity gameEntity2;
        GameEntity gameEntity3 = gameEntity2 = gameEntity != null ? gameEntity : ability.getOwner();
        if (gameEntity2 == null) {
            return false;
        }
        // The client reports every change of Skirk's and Mavuika's bars itself; running the action
        // here as well would count it twice.
        if (NyxHelper.isSkirkEntity(gameEntity2) || MavuikaSpiritHelper.isMavuika(gameEntity2)) {
            return true;
        }
        Object2FloatOpenHashMap<String> object2FloatOpenHashMap =
                new Object2FloatOpenHashMap<String>();
        FightProperty[] fightPropertyArray = FightProperty.values();
        int n = fightPropertyArray.length;
        for (int i = 0; i < n; ++i) {
            FightProperty fightProperty = fightPropertyArray[i];
            object2FloatOpenHashMap.put(
                    fightProperty.name(), gameEntity2.getFightProperty(fightProperty));
        }
        object2FloatOpenHashMap.putAll((Map<String, Float>) ability.getAbilitySpecials());
        float f2 = 0.0f;
        if (abilityModifierAction.ratio != null) {
            f2 = abilityModifierAction.ratio.get(object2FloatOpenHashMap, 0.0f);
        }
        if (f2 == 0.0f && abilityModifierAction.amount != null) {
            f2 = abilityModifierAction.amount.get(object2FloatOpenHashMap, 0.0f);
        }
        int n2 =
                n =
                        abilityModifierAction.ratio != null
                                                && abilityModifierAction.ratio.isDynamic()
                                        || abilityModifierAction.amount != null
                                                && abilityModifierAction.amount.isDynamic()
                                        || abilityModifierAction.ratio != null
                                                && abilityModifierAction.ratio.getConstant() != 0.0f
                                        || abilityModifierAction.amount != null
                                                && abilityModifierAction.amount.getConstant()
                                                        != 0.0f
                                ? 1
                                : 0;
        if (f2 == 0.0f && n == 0) {
            f2 = 1.5f;
        }
        SpecialEnergyBarHelper.ensureAndSync(gameEntity2);
        gameEntity2.addSpecialEnergy(f2);
        SpecialEnergyBarHelper.ensureAndSync(gameEntity2);
        ActionAddSpecialEnergy.syncMavuikaBurst(gameEntity2);
        return true;
    }

    private static void syncMavuikaBurst(GameEntity gameEntity) {
        float f = gameEntity.getFightProperty(FightProperty.FIGHT_PROP_CUR_SPECIAL_ENERGY);
        Map<String, Float> map = gameEntity.getGlobalAbilityValues();
        map.put(BURST_ENERGY_KEY, Float.valueOf(f));
        gameEntity.onAbilityValueUpdate();
        if (gameEntity.getScene() != null && gameEntity.getScene().getHost() != null) {
            gameEntity
                    .getScene()
                    .getHost()
                    .sendPacket(
                            new PacketServerGlobalValueChangeNotify(
                                    gameEntity, BURST_ENERGY_KEY, f));
        }
    }
}
