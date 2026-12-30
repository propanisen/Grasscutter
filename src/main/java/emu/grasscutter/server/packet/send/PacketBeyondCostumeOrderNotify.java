package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.beyond.BeyondOutfitPlans;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondCostumeOrderNotifyOuterClass.BeyondCostumeOrderNotify;

/** The rows of the outfit plan list after one was moved. */
public final class PacketBeyondCostumeOrderNotify extends BasePacket {
    public PacketBeyondCostumeOrderNotify(Player player, Avatar avatar) {
        super(PacketOpcodes.BeyondCostumeOrderNotify);
        setData(
                BeyondCostumeOrderNotify.newBuilder()
                        .setAvatarGuid(avatar.getGuid())
                        .addAllStyleOrderList(
                                PacketBeyondAvatarCostumeDataNotify.order(
                                        BeyondOutfitPlans.state(player, avatar))));
    }
}
