package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.SaveMainCoopRspOuterClass.SaveMainCoopRsp;
import java.util.List;

public class PacketSaveMainCoopRsp extends BasePacket {

    public PacketSaveMainCoopRsp(int chapterId, List<Integer> savePoints, int retcode) {
        super(PacketOpcodes.SaveMainCoopRsp);

        this.setData(SaveMainCoopRsp.newBuilder().setId(chapterId).addAllSavePointIdList(savePoints).setRetcode(retcode));
    }
}
