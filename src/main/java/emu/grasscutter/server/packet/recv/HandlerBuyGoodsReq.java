package emu.grasscutter.server.packet.recv;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.common.ItemParamData;
import emu.grasscutter.data.excels.ItemData;
import emu.grasscutter.game.gcg.*;
import emu.grasscutter.game.inventory.*;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.props.ItemUseOp;
import emu.grasscutter.game.shop.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BuyGoodsReqOuterClass.BuyGoodsReq;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketBuyGoodsRsp;
import emu.grasscutter.utils.Utils;
import java.util.ArrayList;
import java.util.List;

@Opcodes(PacketOpcodes.BuyGoodsReq)
public class HandlerBuyGoodsReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = BuyGoodsReq.parseFrom(payload);
        session.send(
                buy(
                        session,
                        request.getShopType(),
                        request.getGoods().getGoodsId(),
                        request.getBuyCount()));
    }

    /** Buys goods of a shop; also used by the wish screen's purchase (McoinExchangeHcoinBuyGoodsReq). */
    static PacketBuyGoodsRsp buy(GameSession session, int shopType, int goodsId, int buyCount) {
        var shop = session.getServer().getShopSystem();
        var catalog = shop.getShopData().get(shopType);
        if (catalog == null || buyCount <= 0) {
            return new PacketBuyGoodsRsp(Retcode.RET_SVR_ERROR);
        }
        var goods =
                catalog.stream()
                        .filter(item -> item.getGoodsId() == goodsId)
                        .findFirst()
                        .orElse(null);
        if (goods == null || goods.getGoodsItem() == null || goods.getGoodsItem().getCount() <= 0) {
            return new PacketBuyGoodsRsp(Retcode.RET_SVR_ERROR);
        }

        var player = session.getPlayer();
        if (ShopSystem.isMiliastraShop(shopType)) {
            return buyMiliastra(player, goods, shopType, buyCount);
        }
        if (ShopSystem.isCardShop(shopType) && !GcgCollection.canBuy(player, goods.getPrecondition())) {
            return new PacketBuyGoodsRsp(Retcode.RET_SHOP_CONTENT_NOT_MATCH);
        }
        PacketBuyGoodsRsp response;
        synchronized (player.getInventory()) {
            response =
                    purchase(
                            player, shop.getArtifactShop(), goods, shopType, buyCount);
        }
        if (ShopSystem.isCardShop(shopType)) GcgHandbook.check(player);
        return response;
    }

    private static PacketBuyGoodsRsp purchase(
            Player player, ArtifactShop artifactShop, ShopInfo goods, int shopType, int buyCount) {
        int goodsId = goods.getGoodsId();
        int itemId = goods.getGoodsItem().getId();
        if (GiftShop.isListed(goodsId)) {
            if (itemId == GiftShop.BLESSING) {
                if (buyCount != 1)
                    return new PacketBuyGoodsRsp(Retcode.RET_SHOP_BATCH_BUY_COUNT_LIMIT);
                var result = CrystalShop.buyBlessing(player);
                return result == Retcode.RET_SUCC
                        ? new PacketBuyGoodsRsp(shopType, 1, 0, goods, 0)
                        : new PacketBuyGoodsRsp(result);
            }
            if (GiftShop.owns(player, itemId))
                return new PacketBuyGoodsRsp(Retcode.RET_SHOP_BATCH_BUY_COUNT_LIMIT);
        }
        var costume = GameData.getAvatarCostumeDataItemIdMap().get(itemId);
        var limit = player.getGoodsLimit(goodsId);
        if (costume != null && player.getCostumeList() == null) {
            return new PacketBuyGoodsRsp(Retcode.RET_SVR_ERROR);
        }
        if (costume != null && player.getCostumeList().contains(costume.getId())) {
            int soldOut = Math.max(1, goods.getBuyLimit());
            if (limit == null) {
                player.addShopLimit(goodsId, soldOut, 0);
            } else {
                limit.setHasBoughtInPeriod(Math.max(limit.getHasBoughtInPeriod(), soldOut));
                limit.setHasBought(Math.max(limit.getHasBought(), soldOut));
                limit.setNextRefreshTime(0);
                player.save();
            }
            return new PacketBuyGoodsRsp(Retcode.RET_SHOP_BATCH_BUY_COUNT_LIMIT);
        }

        int now = Utils.getCurrentSeconds();
        int nextRefresh = ShopSystem.getShopNextRefreshTime(goods);
        if (nextRefresh > 0 && limit != null && limit.getNextRefreshTime() <= now) {
            if (limit.getNextRefreshTime() > 0) limit.setHasBoughtInPeriod(0);
            limit.setNextRefreshTime(nextRefresh);
            player.save();
        }
        int bought =
                limit == null || GiftShop.isListed(goodsId) ? 0 : limit.getHasBoughtInPeriod();
        int totalBought = limit == null ? 0 : limit.getHasBought();
        if ((long) bought + buyCount > Integer.MAX_VALUE
                || (long) totalBought + buyCount > Integer.MAX_VALUE
                || (goods.getBuyLimit() > 0 && (long) bought + buyCount > goods.getBuyLimit())) {
            return new PacketBuyGoodsRsp(Retcode.RET_SHOP_BATCH_BUY_COUNT_LIMIT);
        }

        var costs = new ArrayList<ItemParamData>();
        if (goods.getCostItemList() != null) costs.addAll(goods.getCostItemList());
        int scoin = ReputationDiscount.price(player, shopType, goods.getScoin());
        costs.add(new ItemParamData(202, scoin));
        costs.add(new ItemParamData(201, goods.getHcoin()));
        costs.add(new ItemParamData(203, goods.getMcoin()));

        var inventory = player.getInventory();
        var piece = artifactShop.getPiece(goodsId);
        var item = GameData.getItemDataMap().get(itemId);
        int itemCount;
        try {
            itemCount = Math.multiplyExact(buyCount, goods.getGoodsItem().getCount());
        } catch (ArithmeticException overflow) {
            return new PacketBuyGoodsRsp(Retcode.RET_SVR_ERROR);
        }

        if (costume != null && itemCount != 1) {
            return new PacketBuyGoodsRsp(Retcode.RET_SHOP_BATCH_BUY_COUNT_LIMIT);
        }
        if (costume != null && !hasCostumeUseAction(item)) {
            // Known costumes can be delivered directly when legacy item data omits the use action.
            if (!inventory.payItems(costs, buyCount)) {
                return new PacketBuyGoodsRsp(Retcode.RET_SHOP_CONTENT_NOT_MATCH);
            }
            player.addCostume(costume.getId());
        } else {
            List<GameItem> output;
            if (piece != null) {
                var relics = inventory.getInventoryTab(ItemType.ITEM_RELIQUARY);
                if (itemCount > relics.getMaxCapacity() - relics.getSize()) {
                    return new PacketBuyGoodsRsp(Retcode.RET_PACK_EXCEED_MAX_WEIGHT);
                }
                output = new ArrayList<>(itemCount);
                for (int i = 0; i < itemCount; i++) output.add(artifactShop.roll(piece));
            } else {
                try {
                    output = InventoryGrantBuilder.create(item, itemCount, 1);
                } catch (IllegalArgumentException invalidOutput) {
                    return new PacketBuyGoodsRsp(Retcode.RET_SVR_ERROR);
                }
            }
            // The inventory checks admission before it authorizes the payment.
            var receipt =
                    inventory.addItems(
                            output,
                            ActionReason.Shop,
                            InventoryAddPolicy.ALL_OR_NOTHING,
                            () -> inventory.payItems(costs, buyCount),
                            () -> {});
            if (!receipt.allAccepted()) {
                if (receipt.entries().isEmpty())
                    return new PacketBuyGoodsRsp(Retcode.RET_SVR_ERROR);
                var status = receipt.entries().getFirst().status();
                if (costume == null || status != InventoryAddResult.Status.EFFECT_FAILED) {
                    return new PacketBuyGoodsRsp(
                            switch (status) {
                                case AUTHORIZATION_FAILED -> Retcode.RET_SHOP_CONTENT_NOT_MATCH;
                                case CAPACITY_FULL -> Retcode.RET_PACK_EXCEED_MAX_WEIGHT;
                                case STACK_LIMIT -> Retcode.RET_ITEM_EXCEED_LIMIT;
                                default -> Retcode.RET_SVR_ERROR;
                            });
                }
            }
            if (costume != null && !player.getCostumeList().contains(costume.getId())) {
                player.addCostume(costume.getId());
            }
        }

        player.addShopLimit(goodsId, buyCount, nextRefresh);
        // Return the server's full goods and updated stock.
        return new PacketBuyGoodsRsp(shopType, buyCount, bought + buyCount, goods, nextRefresh, scoin);
    }

    /** The Miliastra merchant: its goods and currencies live in the Miliastra inventory. */
    private static PacketBuyGoodsRsp buyMiliastra(
            Player player, ShopInfo goods, int shopType, int buyCount) {
        int goodsId = goods.getGoodsId();
        var limit = player.getGoodsLimit(goodsId);
        int bought = limit == null ? 0 : limit.getHasBoughtInPeriod();
        if (goods.getBuyLimit() > 0 && (long) bought + buyCount > goods.getBuyLimit())
            return new PacketBuyGoodsRsp(Retcode.RET_SHOP_BATCH_BUY_COUNT_LIMIT);
        var result = emu.grasscutter.game.beyond.BeyondInventorySystem.buy(player, goods, buyCount);
        if (result != Retcode.RET_SUCC) return new PacketBuyGoodsRsp(result);
        player.addShopLimit(goodsId, buyCount, 0);
        return new PacketBuyGoodsRsp(shopType, buyCount, bought + buyCount, goods, 0);
    }

    private static boolean hasCostumeUseAction(ItemData item) {
        return item != null
                && item.isUseOnGain()
                && item.getItemType() == ItemType.ITEM_MATERIAL
                && item.getMaterialType() == MaterialType.MATERIAL_COSTUME
                && item.getItemUseActions() != null
                && item.getItemUseActions().stream()
                        .anyMatch(action ->
                                action != null
                                        && action.getItemUseOp()
                                                == ItemUseOp.ITEM_USE_GAIN_COSTUME);
    }
}
