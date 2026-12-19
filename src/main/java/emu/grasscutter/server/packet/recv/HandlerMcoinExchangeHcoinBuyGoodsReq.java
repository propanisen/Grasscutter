package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BuyGoodsRspOuterClass.BuyGoodsRsp;
import emu.grasscutter.net.proto.McoinExchangeHcoinBuyGoodsReqOuterClass.McoinExchangeHcoinBuyGoodsReq;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketMcoinExchangeHcoinBuyGoodsRsp;

/**
 * Buying from the wish screen (7.3), for example Intertwined Fates when none are left. The client
 * sends one request: exchange {@code mcoin_cost} Genesis Crystals for Primogems when the
 * Primogems are short, then buy the goods. Without a reply the client waits until it reports a
 * connection timeout.
 */
@Opcodes(PacketOpcodes.McoinExchangeHcoinBuyGoodsReq)
public class HandlerMcoinExchangeHcoinBuyGoodsReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = McoinExchangeHcoinBuyGoodsReq.parseFrom(payload);
        var player = session.getPlayer();
        int mcoin = req.getMcoinCost();

        if (mcoin < 0 || player.getCrystals() < mcoin) {
            session.send(
                    new PacketMcoinExchangeHcoinBuyGoodsRsp(
                            req, Retcode.RET_SHOP_CONTENT_NOT_MATCH_VALUE, null));
            return;
        }
        if (mcoin > 0) {
            // One Genesis Crystal buys one Primogem, whatever hcoin says; the exchange stands even
            // if the purchase fails.
            player.setCrystals(player.getCrystals() - mcoin);
            player.setPrimogems(player.getPrimogems() + mcoin);
            player.save();
        }

        var bought =
                BuyGoodsRsp.parseFrom(
                        HandlerBuyGoodsReq.buy(
                                        session,
                                        req.getShopType(),
                                        req.getGoods().getGoodsId(),
                                        req.getBuyCount())
                                .getData());
        session.send(new PacketMcoinExchangeHcoinBuyGoodsRsp(req, bought.getRetcode(), bought));
    }
}
