package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.UnlockCoopChapterRspOuterClass.UnlockCoopChapterRsp;

public class PacketUnlockCoopChapterRsp extends BasePacket {

    public PacketUnlockCoopChapterRsp(int chapterId, int retcode) {
        super(PacketOpcodes.UnlockCoopChapterRsp);

        this.setData(UnlockCoopChapterRsp.newBuilder().setChapterId(chapterId).setRetcode(retcode));
    }
}
