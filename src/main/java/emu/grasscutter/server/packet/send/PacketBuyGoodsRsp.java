package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.shop.ShopGoodsBuilder;
import emu.grasscutter.game.shop.ShopInfo;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.*;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;

public class PacketBuyGoodsRsp extends BasePacket {
    public PacketBuyGoodsRsp(
            int shopType, int buyCount, int boughtNum, ShopInfo shopInfo, int nextRefreshTime) {
        this(shopType, buyCount, boughtNum, shopInfo, nextRefreshTime, shopInfo.getScoin());
    }

    /** {@code scoin} is the Mora price for this player. */
    public PacketBuyGoodsRsp(
            int shopType,
            int buyCount,
            int boughtNum,
            ShopInfo shopInfo,
            int nextRefreshTime,
            int scoin) {
        super(PacketOpcodes.BuyGoodsRsp);

        BuyGoodsRspOuterClass.BuyGoodsRsp buyGoodsRsp =
                BuyGoodsRspOuterClass.BuyGoodsRsp.newBuilder()
                        .setShopType(shopType)
                        .setBuyCount(buyCount)
                        .addGoodsList(
                                ShopGoodsBuilder.fromShopInfo(shopInfo, boughtNum, nextRefreshTime)
                                        .setScoin(scoin))
                        .build();

        this.setData(buyGoodsRsp);
    }

    public PacketBuyGoodsRsp(Retcode retcode) {
        super(PacketOpcodes.BuyGoodsRsp);
        this.setData(
                BuyGoodsRspOuterClass.BuyGoodsRsp.newBuilder()
                        .setRetcode(retcode.getNumber())
                        .build());
    }
}
