package emu.grasscutter.game.shop;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.ShopExcelData;
import emu.grasscutter.game.city.*;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.net.proto.ShopOuterClass.Shop;
import java.util.Map;
import java.util.function.*;

/**
 * The lower Mora prices of some merchants for reputation in their city. The client works out what
 * it shows from the city and its level, so the server has to charge the same.
 */
public final class ReputationDiscount {
    /** The merchants with a discount: the shop type of the goods and the row of the merchant. */
    private static final Map<Integer, Integer> SHOPS =
            Map.ofEntries(
                    Map.entry(1004, 203),
                    Map.entry(1005, 204),
                    Map.entry(1008, 302),
                    Map.entry(1010, 303),
                    Map.entry(1056, 404),
                    Map.entry(1058, 406),
                    Map.entry(1073, 503),
                    Map.entry(1074, 504),
                    Map.entry(1093, 606),
                    Map.entry(1094, 607),
                    Map.entry(1113, 702),
                    Map.entry(1117, 706),
                    Map.entry(1130, 803),
                    Map.entry(1134, 806),
                    Map.entry(1151, 903),
                    Map.entry(1153, 905));

    private ReputationDiscount() {}

    private static ShopExcelData shop(int shopType) {
        Integer shopId = SHOPS.get(shopType);
        return shopId == null ? null : GameData.getShopExcelDataMap().get((int) shopId);
    }

    /** Names the city of the merchant and the player's level there. */
    public static void describe(Player player, int shopType, Shop.Builder message) {
        var shop = shop(shopType);
        if (shop == null) return;
        message.setCityId(shop.getCityId())
                .setCityReputationLevel(new CityReputationManager(player).level(shop.getCityId()));
    }

    /** What one piece costs this player in Mora. */
    public static int price(Player player, int shopType, int scoin) {
        var shop = shop(shopType);
        if (shop == null
                || !isReached(
                        shop,
                        city -> new CityReputationManager(player).level(city),
                        city -> new TribalReputationManager(player).finishedTribes(city),
                        id -> {
                            var quest = player.getQuestManager().getQuestById(id);
                            return quest != null
                                    && quest.getState() == QuestState.QUEST_STATE_FINISHED;
                        })) return scoin;
        return reduced(shop, scoin);
    }

    static int reduced(ShopExcelData shop, int scoin) {
        return (int) ((long) scoin * shop.getScoinDiscountRate() / 100);
    }

    static boolean isReached(
            ShopExcelData shop, IntUnaryOperator level, IntUnaryOperator tribes, IntPredicate quest) {
        if (shop.getScoinDiscountRate() <= 0) return false;
        if (shop.getCityDiscountLevel() > 0)
            return level.applyAsInt(shop.getCityId()) >= shop.getCityDiscountLevel();
        if (shop.getDiscountTribes() > 0)
            return tribes.applyAsInt(shop.getCityId()) >= shop.getDiscountTribes();
        return shop.getDiscountQuest() > 0 && quest.test(shop.getDiscountQuest());
    }
}
