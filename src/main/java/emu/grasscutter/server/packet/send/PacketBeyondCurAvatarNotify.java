package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondCurAvatarNotifyOuterClass.BeyondCurAvatarNotify;

/** The figure used in Miliastra halls. Without it the outfit screen stays empty inside a hall. */
public final class PacketBeyondCurAvatarNotify extends BasePacket {
    public PacketBeyondCurAvatarNotify(long guid) {
        super(PacketOpcodes.BeyondCurAvatarNotify);
        setData(BeyondCurAvatarNotify.newBuilder().setAvatarGuid(guid));
    }
}
