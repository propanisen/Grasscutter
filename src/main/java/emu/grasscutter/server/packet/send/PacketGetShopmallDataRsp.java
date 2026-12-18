package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetShopmallDataRspOuterClass.GetShopmallDataRsp;
import java.util.List;

public class PacketGetShopmallDataRsp extends BasePacket {
    /** The Teyvat shop's tabs. */
    static final List<Integer> TEYVAT_SHOPS = List.of(900, 1052, 902, 1001, 903);

    /**
     * The Miliastra merchant's tabs (ShopmallEntranceExcelConfigData): recommended, rerun,
     * costumes, face parts, exchange and the crystal top-up.
     */
    static final List<Integer> BEYOND_SHOPS =
            List.of(104000, 105000, 101000, 102000, 103000, 100000);

    /** The Miliastra merchant asks with one of its SHOP_TYPE_BEYOND_* shop ids (100000-105000). */
    public static boolean isBeyond(int param) {
        return emu.grasscutter.game.shop.ShopSystem.isMiliastraShop(param);
    }

    public PacketGetShopmallDataRsp() {
        this(0, 0);
    }

    /** Echoes the request's param and LJANDMBKAOI, as the official reply does. */
    public PacketGetShopmallDataRsp(int param, int ljandmbkaoi) {
        super(PacketOpcodes.GetShopmallDataRsp);
        this.setData(
                GetShopmallDataRsp.newBuilder()
                        .addAllShopTypeList(isBeyond(param) ? BEYOND_SHOPS : TEYVAT_SHOPS)
                        .setParam(param)
                        .setLJANDMBKAOI(ljandmbkaoi)
                        .build());
    }
}
