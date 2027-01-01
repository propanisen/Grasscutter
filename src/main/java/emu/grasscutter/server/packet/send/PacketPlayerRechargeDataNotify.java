package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.shop.CrystalShop;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.PlayerRechargeDataNotifyOuterClass.PlayerRechargeDataNotify;
import emu.grasscutter.net.proto.ProductPriceTierOuterClass.ProductPriceTier;

/** The products of the shop with their price tier. The client asks for the prices of these. */
public class PacketPlayerRechargeDataNotify extends BasePacket {
    public PacketPlayerRechargeDataNotify(Player player) {
        super(PacketOpcodes.PlayerRechargeDataNotify);
        var data =
                PlayerRechargeDataNotify.newBuilder()
                        .setCardProductRemainDays(player.getMoonCardRemainDays());
        CrystalShop.products()
                .forEach(
                        (product, tier) ->
                                data.addProductPriceTierList(
                                        ProductPriceTier.newBuilder()
                                                .setProductId(product)
                                                .setPriceTier(tier)));
        this.setData(data);
    }
}
