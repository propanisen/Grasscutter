package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondCostumeSetInfo._BeyondCostumeSetInfo;
import emu.grasscutter.net.proto.BeyondCostumeSetUpdateNotifyOuterClass.BeyondCostumeSetUpdateNotify;

/** One saved outfit plan. The full list would switch an open plan list to the other figure. */
public final class PacketBeyondCostumeSetUpdateNotify extends BasePacket {
    public PacketBeyondCostumeSetUpdateNotify(Avatar avatar, _BeyondCostumeSetInfo plan) {
        super(PacketOpcodes.BeyondCostumeSetUpdateNotify);
        setData(
                BeyondCostumeSetUpdateNotify.newBuilder()
                        .setAvatarGuid(avatar.getGuid())
                        .addCostumeSetList(plan));
    }
}
