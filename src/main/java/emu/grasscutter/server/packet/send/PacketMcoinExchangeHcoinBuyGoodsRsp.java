package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BuyGoodsRspOuterClass.BuyGoodsRsp;
import emu.grasscutter.net.proto.McoinExchangeHcoinBuyGoodsReqOuterClass.McoinExchangeHcoinBuyGoodsReq;
import emu.grasscutter.net.proto.McoinExchangeHcoinBuyGoodsRspOuterClass.McoinExchangeHcoinBuyGoodsRsp;

public class PacketMcoinExchangeHcoinBuyGoodsRsp extends BasePacket {
    public PacketMcoinExchangeHcoinBuyGoodsRsp(
            McoinExchangeHcoinBuyGoodsReq req, int retcode, BuyGoodsRsp bought) {
        super(PacketOpcodes.McoinExchangeHcoinBuyGoodsRsp);
        var rsp =
                McoinExchangeHcoinBuyGoodsRsp.newBuilder()
                        .setRetcode(retcode)
                        .setShopType(req.getShopType())
                        .setBuyCount(req.getBuyCount())
                        .setMcoinCost(req.getMcoinCost())
                        .setHcoin(req.getHcoin());
        if (bought != null) rsp.addAllGoodsList(bought.getGoodsListList());
        this.setData(rsp.build());
    }
}
