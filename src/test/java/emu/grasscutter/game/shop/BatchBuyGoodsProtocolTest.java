package emu.grasscutter.game.shop;

import static org.junit.jupiter.api.Assertions.assertEquals;

import emu.grasscutter.net.proto.BatchBuyGoodsReqOuterClass.BatchBuyGoodsReq;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

final class BatchBuyGoodsProtocolTest {
    @Test
    void readsARequestLoggedFromA73Client() throws Exception {
        // Three kitchen shelves for 40 coins each in the realm depot.
        var req =
                BatchBuyGoodsReq.parseFrom(
                        HexFormat.of()
                                .parseHex("322922250a0508cc011028100118d2810d28634a0608b1dd1610"
                                        + "0158e09e8cd207700378c0adabd9064803589808"));
        assertEquals(1048, req.getShopType());
        assertEquals(1, req.getBuyGoodsListCount());
        assertEquals(213202, req.getBuyGoodsList(0).getGoods().getGoodsId());
        assertEquals(3, req.getBuyGoodsList(0).getBuyCount());
    }
}
