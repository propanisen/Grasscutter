package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.MainCoopOuterClass.MainCoop;
import emu.grasscutter.net.proto.StartCoopPointRspOuterClass.StartCoopPointRsp;

public class PacketStartCoopPointRsp extends BasePacket {

    public PacketStartCoopPointRsp(int coopPoint, MainCoop mainCoop) {
        super(PacketOpcodes.StartCoopPointRsp);

        this.setData(
                StartCoopPointRsp.newBuilder()
                        .setCoopPoint(coopPoint)
                        .setIsStart(true)
                        .setStartMainCoop(mainCoop));
    }

    /** The point cannot be started. */
    public PacketStartCoopPointRsp(int coopPoint, int retcode) {
        super(PacketOpcodes.StartCoopPointRsp);

        this.setData(StartCoopPointRsp.newBuilder().setCoopPoint(coopPoint).setRetcode(retcode));
    }
}
