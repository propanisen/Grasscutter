package emu.grasscutter.game.ability;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.entity.EntityAvatar;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.FightProperty;
import emu.grasscutter.net.proto.PropChangeReasonOuterClass;
import emu.grasscutter.server.packet.send.PacketAvatarFightPropUpdateNotify;
import emu.grasscutter.server.packet.send.PacketEntityFightPropChangeReasonNotify;
import emu.grasscutter.server.packet.send.PacketEntityFightPropUpdateNotify;
import emu.grasscutter.server.packet.send.PacketServerGlobalValueChangeNotify;
import java.util.Arrays;

/**
 * Skirk's Serpent's Subtlety. Her client runs the ability and reports every change as a signed
 * amount: +45 (+10 at C2) for the Skill, +8 per absorbed rift, -1.4 every 0.2 s while her mode
 * runs and -100 when it ends. The server only adds these up. The one thing the client does not
 * report is what her Burst costs.
 */
public final class SkirkCunningBridge {
    private SkirkCunningBridge() {}

    /** Applies one change the client reported. */
    public static void onClientEnergy(Player player, EntityAvatar skirk, float change) {
        if (player == null || skirk == null || change == 0f || !Float.isFinite(change)) {
            return;
        }
        float before = skirk.getFightProperty(FightProperty.FIGHT_PROP_CUR_SPECIAL_ENERGY);
        float after = afterChange(before, change);
        if (after != before) {
            syncBar(player, skirk, after);
        }
    }

    static float afterChange(float before, float change) {
        float from = Float.isNaN(before) ? 0f : before;
        return Math.max(0f, Math.min(SkirkCunningHelper.BAR_MAX, from + change));
    }

    /** Havoc: Ruin (11145) uses up the whole bar. Havoc: Extinction, inside her mode, is free. */
    public static void onBurstSkill(Player player, EntityAvatar skirk) {
        syncBar(player, skirk, 0f);
    }

    public static void syncBar(Player player, EntityAvatar entityAvatar, float f) {
        if (player == null || entityAvatar == null || !NyxHelper.isSkirkEntity(entityAvatar)) {
            return;
        }
        NyxHelper.ensureSkirkNyxBounds(entityAvatar);
        float f2 = SkirkCunningBridge.safeNyx(entityAvatar);
        float f3 = NyxHelper.clampNyx(entityAvatar, f);
        float f4 = f3 - f2;
        entityAvatar.getGlobalAbilityValues().put("NyxValue", Float.valueOf(f3));
        entityAvatar.getGlobalAbilityValues().put("NyxValueMax", Float.valueOf(100.0f));
        entityAvatar.getGlobalAbilityValues().put("NyxValueMin", Float.valueOf(0.0f));
        entityAvatar.setFightProperty(FightProperty.FIGHT_PROP_MAX_SPECIAL_ENERGY, 100.0f);
        entityAvatar.setFightProperty(FightProperty.FIGHT_PROP_START_SPECIAL_ENERGY, 50.0f);
        entityAvatar.setFightProperty(FightProperty.FIGHT_PROP_CUR_SPECIAL_ENERGY, f3);
        entityAvatar
                .getAvatar()
                .setFightProperty(FightProperty.FIGHT_PROP_MAX_SPECIAL_ENERGY, 100.0f);
        entityAvatar
                .getAvatar()
                .setFightProperty(FightProperty.FIGHT_PROP_START_SPECIAL_ENERGY, 50.0f);
        entityAvatar.getAvatar().setFightProperty(FightProperty.FIGHT_PROP_CUR_SPECIAL_ENERGY, f3);
        entityAvatar.onAbilityValueUpdate();
        player.sendPacket(new PacketServerGlobalValueChangeNotify(entityAvatar, "NyxValue", f3));
        player.sendPacket(
                new PacketServerGlobalValueChangeNotify(entityAvatar, "NyxValueMax", 100.0f));
        player.sendPacket(
                new PacketServerGlobalValueChangeNotify(entityAvatar, "NyxValueMin", 0.0f));
        PacketEntityFightPropUpdateNotify packetEntityFightPropUpdateNotify =
                new PacketEntityFightPropUpdateNotify(
                        (GameEntity) entityAvatar,
                        Arrays.asList(
                                FightProperty.FIGHT_PROP_CUR_SPECIAL_ENERGY,
                                FightProperty.FIGHT_PROP_MAX_SPECIAL_ENERGY,
                                FightProperty.FIGHT_PROP_START_SPECIAL_ENERGY));
        player.sendPacket(packetEntityFightPropUpdateNotify);
        if (entityAvatar.getScene() != null) {
            entityAvatar.getScene().broadcastPacket(packetEntityFightPropUpdateNotify);
        }
        player.sendPacket(
                new PacketAvatarFightPropUpdateNotify(
                        entityAvatar.getAvatar(), FightProperty.FIGHT_PROP_CUR_SPECIAL_ENERGY));
        player.sendPacket(
                new PacketAvatarFightPropUpdateNotify(
                        entityAvatar.getAvatar(), FightProperty.FIGHT_PROP_MAX_SPECIAL_ENERGY));
        player.sendPacket(
                new PacketAvatarFightPropUpdateNotify(
                        entityAvatar.getAvatar(), FightProperty.FIGHT_PROP_START_SPECIAL_ENERGY));
        if (Math.abs(f4) > 0.001f) {
            PacketEntityFightPropChangeReasonNotify packetEntityFightPropChangeReasonNotify =
                    new PacketEntityFightPropChangeReasonNotify(
                            (GameEntity) entityAvatar,
                            FightProperty.FIGHT_PROP_CUR_SPECIAL_ENERGY,
                            Float.valueOf(f4),
                            PropChangeReasonOuterClass.PropChangeReason
                                    .PropChangeReason_PROP_CHANGE_ABILITY);
            player.sendPacket(packetEntityFightPropChangeReasonNotify);
            if (entityAvatar.getScene() != null) {
                entityAvatar.getScene().broadcastPacket(packetEntityFightPropChangeReasonNotify);
            }
        }
        Grasscutter.getLogger().debug("Skirk cunning sync now=" + f3);
    }

    private static float safeNyx(EntityAvatar entityAvatar) {
        float f = NyxHelper.getNyx(entityAvatar);
        return Float.isNaN(f) ? 0.0f : f;
    }
}
