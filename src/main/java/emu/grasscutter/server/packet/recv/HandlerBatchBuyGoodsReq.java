package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BatchBuyGoodsReqOuterClass.BatchBuyGoodsReq;
import emu.grasscutter.net.proto.BuyGoodsRspOuterClass.BuyGoodsRsp;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketBatchBuyGoodsRsp;

/** Purchases in the realm depot, one or several goods at once. */
@Opcodes(PacketOpcodes.BatchBuyGoodsReq)
public class HandlerBatchBuyGoodsReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = BatchBuyGoodsReq.parseFrom(payload);
        var response = PacketBatchBuyGoodsRsp.start(req);
        int firstError = 0;

        for (var param : req.getBuyGoodsListList()) {
            var bought =
                    BuyGoodsRsp.parseFrom(
                            HandlerBuyGoodsReq.buy(
                                            session,
                                            req.getShopType(),
                                            param.getGoods().getGoodsId(),
                                            param.getBuyCount())
                                    .getData());
            if (bought.getRetcode() == 0) {
                response.addAllGoodsList(bought.getGoodsListList()).addBuyGoodsList(param);
            } else if (firstError == 0) {
                firstError = bought.getRetcode();
            }
        }

        // Goods that were paid for must reach the client, even if another one failed.
        if (response.getGoodsListCount() == 0) response.setRetcode(firstError);
        session.send(new PacketBatchBuyGoodsRsp(response));
    }
}
