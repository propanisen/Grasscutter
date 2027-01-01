package emu.grasscutter.game.shop;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.*;
import emu.grasscutter.data.common.ItemParamData;
import emu.grasscutter.data.excels.ShopGoodsData;
import emu.grasscutter.server.game.*;
import emu.grasscutter.utils.ServerClock;
import emu.grasscutter.utils.Utils;
import it.unimi.dsi.fastutil.ints.*;
import java.util.*;
import lombok.Getter;

public class ShopSystem extends BaseGameSystem {
    private static final int REFRESH_HOUR = 4;
    private final Int2ObjectMap<List<ShopInfo>> shopData;
    private final Int2ObjectMap<List<ItemParamData>> shopChestData;

    @Getter private final ArtifactShop artifactShop = new ArtifactShop();

    public ShopSystem(GameServer server) {
        super(server);
        this.shopData = new Int2ObjectOpenHashMap<>();
        this.shopChestData = new Int2ObjectOpenHashMap<>();
        this.load();
    }

    public static int getShopNextRefreshTime(ShopInfo shopInfo) {
        return switch (shopInfo.getShopRefreshType()) {
            case SHOP_REFRESH_DAILY ->
                    Utils.getNextTimestampOfThisHour(
                            REFRESH_HOUR, ServerClock.zone(), shopInfo.getShopRefreshParam());
            case SHOP_REFRESH_WEEKLY ->
                    Utils.getNextTimestampOfThisHourInNextWeek(
                            REFRESH_HOUR, ServerClock.zone(), shopInfo.getShopRefreshParam());
            case SHOP_REFRESH_MONTHLY ->
                    Utils.getNextTimestampOfThisHourInNextMonth(
                            REFRESH_HOUR, ServerClock.zone(), shopInfo.getShopRefreshParam());
            default -> 0;
        };
    }

    public Int2ObjectMap<List<ShopInfo>> getShopData() {
        return shopData;
    }

    public List<ItemParamData> getShopChestData(int chestId) {
        return this.shopChestData.get(chestId);
    }

    private void loadShop() {
        getShopData().clear();
        try {
            List<ShopTable> banners = DataLoader.loadList("Shop.json", ShopTable.class);
            if (banners.size() > 0) {
                for (ShopTable shopTable : banners) {
                    shopTable.getItems().forEach(ShopInfo::removeVirtualCosts);
                    getShopData().put(shopTable.getShopId(), shopTable.getItems());
                }
                Grasscutter.getLogger().debug("Shop data successfully loaded.");
            } else {
                Grasscutter.getLogger().error("Unable to load shop data. Shop data size is 0.");
            }
        } catch (Exception e) {
            Grasscutter.getLogger().error("Unable to load shop data.", e);
        }
    }

    /** Wolfy's shop in the Imaginarium Theater. */
    private static final int THEATER_SHOP = 2100;

    /** The shops for the card game: cards, card looks, card backs and boards, more looks. */
    private static final int FIRST_CARD_SHOP = 2000;

    private static final int LAST_CARD_SHOP = 2003;

    public static boolean isCardShop(int shopId) {
        return shopId >= FIRST_CARD_SHOP && shopId <= LAST_CARD_SHOP;
    }

    /** The Miliastra merchant's SHOP_TYPE_BEYOND_* shops, 100000-105000. */
    public static boolean isMiliastraShop(int shopId) {
        return shopId >= 100000 && shopId <= 105999;
    }

    private void loadShopChest() {
        shopChestData.clear();
        try {
            Map<Integer, String> chestMap =
                    DataLoader.loadMap("ShopChest.v2.json", Integer.class, String.class);
            chestMap.forEach((chestId, itemStr) -> {
                if (itemStr.isEmpty()) return;
                var entries = itemStr.split(",");
                var list = new ArrayList<ItemParamData>(entries.length);
                for (var entry : entries) {
                    var idAndCount = entry.split(":");
                    int id = Integer.parseInt(idAndCount[0]);
                    int count = Integer.parseInt(idAndCount[1]);
                    list.add(new ItemParamData(id, count));
                }
                this.shopChestData.put((int) chestId, list);
            });
            Grasscutter.getLogger().debug("Loaded " + chestMap.size() + " ShopChest entries.");
        } catch (Exception e) {
            Grasscutter.getLogger().error("Unable to load ShopChest data.", e);
        }
    }

    public synchronized void load() {
        loadShop();
        loadShopChest();
        loadArtifactShop();
    }

    /**
     * Lists the 5-star artifacts. Called on its own after the resources finish loading, because the
     * shop system is built before them and has no item data to work from yet.
     */
    /**
     * Fills the shops that Shop.json does not define from the excel data. Runs after the resources
     * have loaded: the shop system itself is built before them, when the excel data is still empty.
     */
    private void loadExcelShops() {
        // Shop.json is the curated source and every one of its shops also exists in the
        // excel data, so appending there would list those items twice. Fill only the
        // shops it does not define. The Miliastra merchant's shops are not in Shop.json,
        // so they always come from the excel data.
        GameData.getShopGoodsDataEntries()
                .forEach((k, v) -> {
                    int shopId = k.intValue();
                    if (getShopData().containsKey(shopId)) return;
                    if (!GAME_OPTIONS.enableShopItems
                            && !isMiliastraShop(shopId)
                            && !isCardShop(shopId)
                            && shopId != THEATER_SHOP) return;

                    var items = new ArrayList<ShopInfo>(v.size());
                    for (ShopGoodsData sgd : v) {
                        items.add(new ShopInfo(sgd));
                    }
                    getShopData().put(shopId, items);
                });
    }

    public synchronized void loadArtifactShop() {
        loadExcelShops();
        Grasscutter.getLogger()
                .info(
                        "Miliastra merchant: {} goods",
                        getShopData().int2ObjectEntrySet().stream()
                                .filter(e -> isMiliastraShop(e.getIntKey()))
                                .mapToInt(e -> e.getValue().size())
                                .sum());
        this.artifactShop.install(getShopData());
        GiftShop.install(getShopData());
    }

    public GameServer getServer() {
        return server;
    }
}
