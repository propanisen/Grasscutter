package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.CoopProgressUpdateNotifyOuterClass.CoopProgressUpdateNotify;

public class PacketCoopProgressUpdateNotify extends BasePacket {

    public PacketCoopProgressUpdateNotify(int currentPoint) {
        super(PacketOpcodes.CoopProgressUpdateNotify);

        this.setData(CoopProgressUpdateNotify.newBuilder().setCurCoopPoint(currentPoint).setIsHaveProgress(currentPoint != 0));
    }
}
