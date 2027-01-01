package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.RechargeRspOuterClass.RechargeRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;

public class PacketRechargeRsp extends BasePacket {
    /** A success would make the client open its payment window, which has nothing to talk to. */
    public PacketRechargeRsp(String productId, Retcode retcode) {
        super(PacketOpcodes.RechargeRsp);
        this.setData(
                RechargeRsp.newBuilder().setProductId(productId).setRetcode(retcode.getNumber()));
    }
}
