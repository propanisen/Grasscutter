package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.CoopPointOuterClass.CoopPoint;
import emu.grasscutter.net.proto.CoopPointUpdateNotifyOuterClass.CoopPointUpdateNotify;

public class PacketCoopPointUpdateNotify extends BasePacket {

    public PacketCoopPointUpdateNotify(CoopPoint point) {
        super(PacketOpcodes.CoopPointUpdateNotify);

        this.setData(CoopPointUpdateNotify.newBuilder().setCoopPoint(point));
    }
}
