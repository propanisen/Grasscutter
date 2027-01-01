package emu.grasscutter.game.home;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.common.ItemParamData;
import emu.grasscutter.data.excels.HomeWorldLeastShopData;
import emu.grasscutter.data.excels.HomeWorldLimitShopData;
import emu.grasscutter.game.inventory.*;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.net.proto.HomeLimitedShopGoodsOuterClass.HomeLimitedShopGoods;
import emu.grasscutter.net.proto.ItemParamOuterClass.ItemParam;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.utils.ServerClock;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.function.IntPredicate;

/**
 * The travelling salesman of the Serenitea Pot. His goods change every Monday at 04:00 (server
 * time). In the original he only comes at the weekend; here he stays all week.
 */
public final class HomeLimitedShop {
    private HomeLimitedShop() {}

    /** {open, close} in epoch seconds of the current week. */
    public static long[] times(ZonedDateTime now) {
        var open =
                now.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                        .with(LocalTime.of(4, 0));
        if (open.isAfter(now)) open = open.minusWeeks(1);
        return new long[] {open.toEpochSecond(), open.plusWeeks(1).toEpochSecond()};
    }

    /**
     * The goods of one week. They follow from the owner and the week alone, so they stay the same
     * after a restart; a higher trust rank only adds goods.
     */
    static List<HomeWorldLimitShopData> draw(
            Collection<HomeWorldLimitShopData> goods,
            Collection<HomeWorldLeastShopData> counts,
            int level,
            long seed,
            IntPredicate questFinished) {
        var result = new ArrayList<HomeWorldLimitShopData>();
        int rank = Math.min(level, counts.stream().mapToInt(c -> c.getLevel()).max().orElse(0));
        counts.stream()
                .filter(c -> c.getLevel() == rank)
                .sorted(Comparator.comparingInt(HomeWorldLeastShopData::getPoolID))
                .forEach(c -> {
                    var random = new Random(seed * 31 + c.getPoolID());
                    // Weighted order: the smaller the drawn number, the earlier the goods.
                    var order = new TreeMap<Double, HomeWorldLimitShopData>();
                    goods.stream()
                            .filter(g -> g.getPoolID() == c.getPoolID() && g.getWeight() > 0)
                            .sorted(Comparator.comparingInt(HomeWorldLimitShopData::getGoodsId))
                            .forEach(g ->
                                    order.put(
                                            -Math.log(1 - random.nextDouble()) / g.getWeight(), g));
                    order.values().stream()
                            .filter(g -> g.getNeededQuests().stream().allMatch(questFinished::test))
                            .limit(c.getCount())
                            .forEach(result::add);
                });
        return result;
    }

    private static List<HomeWorldLimitShopData> offers(GameHome home, long open) {
        var owner = home.getPlayer();
        return draw(
                GameData.getHomeWorldLimitShopDataMap().values(),
                GameData.getHomeWorldLeastShopDataMap().values(),
                home.getLevel(),
                open * 1_000_003L + home.getOwnerUid(),
                id -> {
                    var quest = owner.getQuestManager().getQuestById(id);
                    return quest != null && quest.getState() == QuestState.QUEST_STATE_FINISHED;
                });
    }

    private static int boughtThisWeek(Player buyer, int goodsId, long open) {
        var limit = buyer.getGoodsLimit(goodsId);
        return limit == null || limit.getNextRefreshTime() <= open
                ? 0
                : limit.getHasBoughtInPeriod();
    }

    private static HomeLimitedShopGoods toProto(
            HomeWorldLimitShopData goods, Player buyer, long open) {
        var proto =
                HomeLimitedShopGoods.newBuilder()
                        .setGoodsId(goods.getGoodsId())
                        .setGoodsItem(item(goods.getItemID(), 1))
                        .setBuyLimit(goods.getBuyLimit())
                        .setBoughtNum(boughtThisWeek(buyer, goods.getGoodsId(), open));
        for (ItemParamData cost : goods.getCosts())
            proto.addCostItemList(item(cost.getId(), cost.getCount()));
        return proto.build();
    }

    private static ItemParam item(int id, int count) {
        return ItemParam.newBuilder().setItemId(id).setCount(count).build();
    }

    public static List<HomeLimitedShopGoods> list(GameHome home, Player buyer) {
        long open = times(ZonedDateTime.now(ServerClock.zone()))[0];
        return offers(home, open).stream().map(goods -> toProto(goods, buyer, open)).toList();
    }

    /** Buys goods and returns the retcode; nothing is paid unless the item fits. */
    public static int buy(GameHome home, Player buyer, int goodsId, int count) {
        long[] times = times(ZonedDateTime.now(ServerClock.zone()));
        var goods =
                offers(home, times[0]).stream()
                        .filter(offer -> offer.getGoodsId() == goodsId)
                        .findFirst()
                        .orElse(null);
        if (goods == null) return Retcode.RET_HOME_LIMITED_SHOP_GOODS_DISABLE_VALUE;
        var inventory = buyer.getInventory();
        synchronized (inventory) {
            int bought = boughtThisWeek(buyer, goodsId, times[0]);
            if (count <= 0 || count > goods.getBuyLimit() - bought)
                return Retcode.RET_SHOP_BATCH_BUY_COUNT_LIMIT_VALUE;
            List<GameItem> output;
            try {
                output =
                        InventoryGrantBuilder.create(
                                GameData.getItemDataMap().get(goods.getItemID()), count, 1);
            } catch (IllegalArgumentException unknownItem) {
                return Retcode.RET_SVR_ERROR_VALUE;
            }
            var receipt =
                    inventory.addItems(
                            output,
                            ActionReason.HomeLimitedShopBuy,
                            InventoryAddPolicy.ALL_OR_NOTHING,
                            () -> inventory.payItems(goods.getCosts(), count),
                            () -> {});
            if (!receipt.allAccepted()) {
                if (receipt.entries().isEmpty()) return Retcode.RET_SVR_ERROR_VALUE;
                return switch (receipt.entries().getFirst().status()) {
                    case AUTHORIZATION_FAILED -> Retcode.RET_SHOP_CONTENT_NOT_MATCH_VALUE;
                    case CAPACITY_FULL -> Retcode.RET_PACK_EXCEED_MAX_WEIGHT_VALUE;
                    case STACK_LIMIT -> Retcode.RET_ITEM_EXCEED_LIMIT_VALUE;
                    default -> Retcode.RET_SVR_ERROR_VALUE;
                };
            }
            var limit = buyer.getGoodsLimit(goodsId);
            if (limit != null && bought == 0) limit.setHasBoughtInPeriod(0);
            buyer.addShopLimit(goodsId, count, (int) times[1]);
            // The mission asks for the salesman in somebody else's teapot.
            if (home.getOwnerUid() != buyer.getUid())
                emu.grasscutter.game.battlepass.BattlePassSystem.count(
                        buyer,
                        emu.grasscutter.game.props.WatcherTriggerType.TRIGGER_HOME_LIMITED_SHOP_BUY,
                        0,
                        count);
            return Retcode.RET_SUCC_VALUE;
        }
    }
}
