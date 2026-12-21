package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.ChangeWorldToSingleModeRspOuterClass.ChangeWorldToSingleModeRsp;

public class PacketChangeWorldToSingleModeRsp extends BasePacket {

    public PacketChangeWorldToSingleModeRsp(int retcode) {
        super(PacketOpcodes.ChangeWorldToSingleModeRsp);
        this.setData(ChangeWorldToSingleModeRsp.newBuilder().setRetcode(retcode).build());
    }
}
