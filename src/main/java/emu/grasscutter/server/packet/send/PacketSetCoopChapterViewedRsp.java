package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.SetCoopChapterViewedRspOuterClass.SetCoopChapterViewedRsp;

public class PacketSetCoopChapterViewedRsp extends BasePacket {

    public PacketSetCoopChapterViewedRsp(int chapterId, int retcode) {
        super(PacketOpcodes.SetCoopChapterViewedRsp);

        this.setData(SetCoopChapterViewedRsp.newBuilder().setChapterId(chapterId).setRetcode(retcode));
    }
}
