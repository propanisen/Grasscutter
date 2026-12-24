package emu.grasscutter.game.ability;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.entity.EntityAvatar;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.FightProperty;
import emu.grasscutter.net.proto.AttackResultOuterClass.AttackResult;

/**
 * Zhongli's sixth constellation: damage taken by the Jade Shield comes back as HP.
 *
 * <p>In the ability data this is not an action but two numbers on the shield itself, so nothing
 * asks the server to heal. The client picks the healing variant of the shield modifier only when
 * the constellation is unlocked, which makes that modifier the sign that hits have to heal.
 */
public final class ShieldHealHelper {
    private static final String SHIELD_MODIFIER = "UNIQUE_Zhongli_RockShield_Heal";
    private static final int CONSTELLATION_ID = 306;

    private int entityId;
    private int modifierId;

    /** The client reports every modifier it adds; only the healing shield is remembered. */
    void onModifierAdded(int entityId, int modifierId, String modifierName) {
        if (!SHIELD_MODIFIER.equals(modifierName)) return;
        this.entityId = entityId;
        this.modifierId = modifierId;
    }

    void onModifierRemoved(int entityId, int modifierId) {
        if (this.modifierId == modifierId && this.entityId == entityId) {
            this.entityId = 0;
            this.modifierId = 0;
        }
    }

    boolean isActive() {
        return this.modifierId != 0;
    }

    /** Heals the active character for a hit that the shield took. */
    public void onHit(Player player, AttackResult hit) {
        float absorbed = absorbed(hit);
        if (!this.isActive() || !(absorbed > 0f) || !Float.isFinite(absorbed)) return;

        EntityAvatar avatar = player.getTeamManager().getCurrentAvatarEntity();
        if (avatar == null || avatar.getId() != hit.getDefenseId()) return;

        var constellation = GameData.getAvatarTalentDataMap().get(CONSTELLATION_ID);
        if (constellation == null || constellation.getParamList() == null) return;
        avatar.heal(
                healAmount(
                        absorbed,
                        avatar.getFightProperty(FightProperty.FIGHT_PROP_MAX_HP),
                        constellation.getParamList()));
    }

    /** damage_shield is the whole hit and damage what got through, so the shield took the rest. */
    static float absorbed(AttackResult hit) {
        return hit.getDamageShield() - hit.getDamage();
    }

    /** Params: share of the damage given back, and the most one hit may heal as a share of max HP. */
    static float healAmount(float absorbed, float maxHp, float[] params) {
        return Math.min(absorbed * params[0], maxHp * params[1]);
    }
}
