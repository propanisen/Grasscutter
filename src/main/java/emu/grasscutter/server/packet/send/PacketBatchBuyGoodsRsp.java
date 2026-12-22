package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BatchBuyGoodsReqOuterClass.BatchBuyGoodsReq;
import emu.grasscutter.net.proto.BatchBuyGoodsRspOuterClass.BatchBuyGoodsRsp;

public class PacketBatchBuyGoodsRsp extends BasePacket {
    public PacketBatchBuyGoodsRsp(BatchBuyGoodsRsp.Builder response) {
        super(PacketOpcodes.BatchBuyGoodsRsp);
        this.setData(response.build());
    }

    /** An answer for this request that does not list any bought goods yet. */
    public static BatchBuyGoodsRsp.Builder start(BatchBuyGoodsReq req) {
        return BatchBuyGoodsRsp.newBuilder()
                .setShopType(req.getShopType())
                .setPPDPCLEBMLN(req.getPPDPCLEBMLN());
    }
}
