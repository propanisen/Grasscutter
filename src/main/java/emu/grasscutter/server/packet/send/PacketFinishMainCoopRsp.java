package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.FinishMainCoopRspOuterClass.FinishMainCoopRsp;

public class PacketFinishMainCoopRsp extends BasePacket {

    public PacketFinishMainCoopRsp(int chapterId, int savePoint, int retcode) {
        super(PacketOpcodes.FinishMainCoopRsp);

        this.setData(FinishMainCoopRsp.newBuilder().setId(chapterId).setEndingSavePointId(savePoint).setRetcode(retcode));
    }
}
