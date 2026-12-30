package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallList._BeyondHallDescriptionStateNotify;

/** Only for the owner: the game needs it before the window "Manage" can open completely. */
public final class PacketBeyondHallDescriptionStateNotify extends BasePacket {
    public PacketBeyondHallDescriptionStateNotify(long hallGuid, String description) {
        super(PacketOpcodes._BeyondHallDescriptionStateNotify);
        setData(
                _BeyondHallDescriptionStateNotify.newBuilder()
                        .setHallGuid(hallGuid)
                        .setDescription(description));
    }
}
