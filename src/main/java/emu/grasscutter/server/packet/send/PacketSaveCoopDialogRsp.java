package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.SaveCoopDialogRspOuterClass.SaveCoopDialogRsp;

public class PacketSaveCoopDialogRsp extends BasePacket {

    public PacketSaveCoopDialogRsp(int chapterId, int dialogId) {
        super(PacketOpcodes.SaveCoopDialogRsp);

        this.setData(SaveCoopDialogRsp.newBuilder().setChapterId(chapterId).setDialogId(dialogId));
    }
}
