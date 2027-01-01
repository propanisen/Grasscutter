package emu.grasscutter.server.packet.send;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.avatar.AvatarCostumeData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.shop.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetShopRspOuterClass;
import emu.grasscutter.net.proto.ShopGoodsOuterClass.ShopGoods;
import emu.grasscutter.net.proto.ShopOuterClass.Shop;
import emu.grasscutter.utils.Utils;
import java.util.*;

public class PacketGetShopRsp extends BasePacket {
    public PacketGetShopRsp(Player player, int shopType) {
        super(PacketOpcodes.GetShopRsp);
        var shop = buildShop(player, shopType);
        player.save();
        this.setData(
                GetShopRspOuterClass.GetShopRsp.newBuilder()
                        .setShop(shop)
                        .setShopType(shopType)
                        .build());
    }

    /** One shop with its goods and the player's purchase counts; the caller saves the player. */
    public static Shop.Builder buildShop(Player player, int shopType) {
        Shop.Builder shop =
                Shop.newBuilder()
                        .setShopType(shopType)
                        .setCityId(1); // mock
        // Field 7 stays empty: with it every goods shows "Höchstmenge an Stellae Fortunae
        // erreicht", and 10 blocks buying.
        ReputationDiscount.describe(player, shopType, shop);

        ShopSystem manager = Grasscutter.getGameServer().getShopSystem();
        if (manager.getShopData().get(shopType) != null) {
            List<ShopInfo> list = manager.getShopData().get(shopType);
            List<ShopGoods> goodsList = new ArrayList<>();
            int shopNextRefreshTime = 0;
            int currentTs = Utils.getCurrentSeconds();

            for (ShopInfo info : list) {
                // The client keeps a rare item buyable even when it is sold out, so an owned one is left out.
                if (GiftShop.isListed(info.getGoodsId())
                        && GiftShop.owns(player, info.getGoodsItem().getId())) continue;
                boolean refreshes = info.getShopRefreshType() != ShopInfo.ShopRefreshType.NONE;
                int nextRefreshTime = ShopSystem.getShopNextRefreshTime(info);
                // Only invent a countdown for goods that actually refresh.
                // One-time skins (SHOP_REFRESH_NONE) must stay at 0 or the costume UI hangs.
                if (refreshes && nextRefreshTime <= 0 && info.getBuyLimit() > 0) {
                    nextRefreshTime =
                            Utils.getNextTimestampOfThisHourInNextMonth(
                                    4, emu.grasscutter.utils.ServerClock.zone(), 1);
                }
                if (!refreshes) {
                    nextRefreshTime = 0;
                }

                ShopLimit currentShopLimit = player.getGoodsLimit(info.getGoodsId());
                int boughtNum = 0;

                if (currentShopLimit != null) {
                    if (refreshes
                            && currentShopLimit.getNextRefreshTime() > 0
                            && currentShopLimit.getNextRefreshTime() <= currentTs) {
                        currentShopLimit.setHasBoughtInPeriod(0);
                        currentShopLimit.setNextRefreshTime(nextRefreshTime);
                    } else if (refreshes
                            && currentShopLimit.getNextRefreshTime() <= 0
                            && nextRefreshTime > 0) {
                        currentShopLimit.setNextRefreshTime(nextRefreshTime);
                    } else if (refreshes
                            && isShifted(currentShopLimit.getNextRefreshTime(), nextRefreshTime)) {
                        currentShopLimit.setNextRefreshTime(nextRefreshTime);
                    } else if (!refreshes && currentShopLimit.getNextRefreshTime() != 0) {
                        // Clear stale countdown left by older shop logic.
                        currentShopLimit.setNextRefreshTime(0);
                    }
                    boughtNum = currentShopLimit.getHasBoughtInPeriod();
                    if (refreshes && currentShopLimit.getNextRefreshTime() > currentTs) {
                        nextRefreshTime = currentShopLimit.getNextRefreshTime();
                    } else if (!refreshes) {
                        nextRefreshTime = 0;
                    }
                } else {
                    player.addShopLimit(info.getGoodsId(), 0, nextRefreshTime);
                }

                // Already-owned costumes: mark sold out so the client shows them as owned and they
                // cannot be bought again.
                boughtNum = Math.max(boughtNum, ownedCostumeBoughtNum(player, info));
                // Counts what the player has, so an item that was removed can be bought again.
                if (GiftShop.isListed(info.getGoodsId())) boughtNum = 0;
                if (info.getBuyLimit() > 0 && boughtNum >= info.getBuyLimit()) {
                    syncSoldOutLimit(player, info.getGoodsId(), boughtNum, nextRefreshTime);
                }

                ShopGoods goods =
                        ShopGoodsBuilder.fromShopInfo(info, boughtNum, nextRefreshTime)
                                .setScoin(ReputationDiscount.price(player, shopType, info.getScoin()))
                                .build();
                goodsList.add(goods);

                if (refreshes
                        && nextRefreshTime > 0
                        && (shopNextRefreshTime == 0 || nextRefreshTime < shopNextRefreshTime)) {
                    shopNextRefreshTime = nextRefreshTime;
                }
            }

            shop.addAllGoodsList(goodsList);
            if (shopNextRefreshTime > 0) {
                shop.setNextRefreshTime(shopNextRefreshTime);
            }
        }

        CrystalShop.fill(shop, player, shopType);
        return shop;
    }

    /** The same change at another hour: the server's time zone was changed since it was saved. */
    static boolean isShifted(int saved, int next) {
        return saved != next && Math.abs((long) saved - next) < 24 * 3600;
    }

    /** Returns buyLimit when the player already owns this costume item; otherwise 0. */
    private static int ownedCostumeBoughtNum(Player player, ShopInfo info) {
        if (info.getGoodsItem() == null || info.getBuyLimit() <= 0) {
            return 0;
        }
        AvatarCostumeData costume =
                GameData.getAvatarCostumeDataItemIdMap().get(info.getGoodsItem().getId());
        if (costume == null) {
            return 0;
        }
        if (player.getCostumeList() != null && player.getCostumeList().contains(costume.getId())) {
            return info.getBuyLimit();
        }
        return 0;
    }

    private static void syncSoldOutLimit(
            Player player, int goodsId, int boughtNum, int nextRefreshTime) {
        ShopLimit limit = player.getGoodsLimit(goodsId);
        if (limit == null) {
            player.addShopLimit(goodsId, boughtNum, nextRefreshTime);
            return;
        }
        if (limit.getHasBoughtInPeriod() < boughtNum) {
            limit.setHasBoughtInPeriod(boughtNum);
        }
        if (limit.getHasBought() < boughtNum) {
            limit.setHasBought(boughtNum);
        }
        limit.setNextRefreshTime(nextRefreshTime);
    }
}
