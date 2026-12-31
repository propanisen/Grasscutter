package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.TakeBackGivingItemRspOuterClass.TakeBackGivingItemRsp;

public final class PacketTakeBackGivingItemRsp extends BasePacket {
    public PacketTakeBackGivingItemRsp(int givingId, boolean success) {
        super(PacketOpcodes.TakeBackGivingItemRsp);
        this.setData(
                TakeBackGivingItemRsp.newBuilder()
                        .setGivingId(givingId)
                        .setRetcode(success ? 0 : Retcode.RET_SVR_ERROR_VALUE));
    }
}
