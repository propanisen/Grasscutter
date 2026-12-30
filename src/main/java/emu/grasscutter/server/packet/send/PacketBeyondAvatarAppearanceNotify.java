package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.beyond.BeyondAvatarSystem;
import emu.grasscutter.game.beyond.BeyondOutfitPlans;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondAvatarAppearanceNotifyOuterClass.BeyondAvatarAppearanceNotify;

/** Tells everybody in the scene what a Miliastra figure wears now. */
public final class PacketBeyondAvatarAppearanceNotify extends BasePacket {
    public PacketBeyondAvatarAppearanceNotify(Player player, Avatar avatar) {
        super(PacketOpcodes.BeyondAvatarAppearanceNotify);
        setData(
                BeyondAvatarAppearanceNotify.newBuilder()
                        .setAvatarGuid(avatar.getGuid())
                        .setCurCostumeSetIndex(
                                BeyondOutfitPlans.state(player, avatar).getCurrentPlan())
                        .setCostumeSet(BeyondAvatarSystem.outfit(avatar)));
    }

    public static void broadcast(Player player, Avatar avatar) {
        var packet = new PacketBeyondAvatarAppearanceNotify(player, avatar);
        if (player.getScene() != null) player.getScene().broadcastPacket(packet);
        else player.sendPacket(packet);
        // The figure standing in the world changes its clothes with this one.
        var entity = player.getTeamManager().getCurrentAvatarEntity();
        if (player.getScene() != null && entity != null && entity.getAvatar() == avatar)
            player.getScene().broadcastPacket(new PacketAvatarChangeCostumeNotify(entity));
    }
}
