package emu.grasscutter.game.beyond;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.net.proto.BeyondGachaInfo._BeyondGachaInfo;
import emu.grasscutter.net.proto.BeyondGachaUpInfo._BeyondGachaUpInfo;
import emu.grasscutter.net.proto.BeyondGachaWishInfo._BeyondGachaWishInfo;
import emu.grasscutter.net.proto.BeyondGachaTypeStateOuterClass.BeyondGachaTypeState;
import emu.grasscutter.net.proto.GetBeyondGachaInfoRsp._GetBeyondGachaInfoRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** All wishes of the resource pack at once; the official rotation is not followed. */
public final class BeyondGachaCatalog {
    private BeyondGachaCatalog() {}

    public static final int STANDARD = 1000;
    public static final int COSTUME = 2000;
    /** The preview of the standard wish is also its schedule. */
    public static final int STANDARD_SCHEDULE = 1;
    public static final int VERIFY_CODE = 7201;
    private static final int STANDARD_TAB = 1;

    private static final Map<Integer, Integer> SUITS = new ConcurrentHashMap<>();
    private static final java.util.Set<Integer> FOR_BOYS = ConcurrentHashMap.newKeySet();

    /** The outfit an event wish is about. */
    static int suitOf(int schedule) {
        banners();
        return SUITS.getOrDefault(schedule, 0);
    }

    private static final class Banners {
        static final List<_BeyondGachaInfo> DATA = load();

        private static List<_BeyondGachaInfo> load() {
            try {
                var result = new ArrayList<_BeyondGachaInfo>();
                for (var element :
                        BeyondItemCatalog.table("BeyondGachaPreviewExcelConfigData.json")) {
                    var row = element.getAsJsonObject();
                    int previewId = row.get("previewId").getAsInt();
                    if (row.has("suitId")) SUITS.put(previewId, row.get("suitId").getAsInt());
                    if (row.has("NIAJDCEFIPM")
                            && row.get("NIAJDCEFIPM").getAsString().endsWith("Boy"))
                        FOR_BOYS.add(previewId);
                    // 998/999 are generic test previews, not a resource-backed costume banner.
                    boolean standard = previewId == STANDARD_SCHEDULE;
                    if (!standard
                            && (!row.has("suitId")
                                    || !BeyondItemCatalog.data()
                                            .suits()
                                            .containsKey(row.get("suitId").getAsInt()))) continue;
                    int tab =
                            standard ? STANDARD_TAB : row.get("OJFNCFEOPCK").getAsInt() + STANDARD_TAB;
                    result.add(
                            _BeyondGachaInfo.newBuilder()
                                    .setScheduleId(previewId)
                                    .setBeyondGachaType(standard ? STANDARD : COSTUME)
                                    .setPreviewId(previewId)
                                    // The newest first.
                                    .setTabId(tab)
                                    .setSortId(tab)
                                    .setBeginTime(1577836800)
                                    .setEndTime(Integer.MAX_VALUE)
                                    .setCostItemId(
                                            standard
                                                    ? BeyondGachaSystem.GEODE_OF_REPLICATION
                                                    : BeyondGachaSystem.ARCANE_KEYSTONE)
                                    .setCostItemNum(BeyondGachaSystem.WISH_COST)
                                    // One of them makes one wish cheaper.
                                    .setDiscountItemId(standard ? 0 : BeyondGachaSystem.STAR_STAMP)
                                    .setDiscountCostItemNum(
                                            standard ? 0 : BeyondGachaSystem.DISCOUNTED_COST)
                                    .build());
                }
                result.sort(java.util.Comparator.comparingInt(_BeyondGachaInfo::getScheduleId));
                return List.copyOf(result);
            } catch (IOException | RuntimeException error) {
                Grasscutter.getLogger().error("Cannot load Beyond banner previews", error);
                return List.of();
            }
        }
    }

    public static List<_BeyondGachaInfo> banners() {
        return Banners.DATA;
    }

    /** What the game shows about the chosen outfit catalogue; choosing one costs nothing here. */
    public static _BeyondGachaWishInfo wishInfo(int catalogue) {
        return _BeyondGachaWishInfo.newBuilder().setWishItemId(catalogue).setIsFree(true).build();
    }

    private static _BeyondGachaUpInfo featured(int rank, List<Integer> items) {
        return _BeyondGachaUpInfo.newBuilder()
                .setBeyondItemParentType(rank)
                .addAllItemIdList(items)
                .build();
    }

    /**
     * The wishes for one figure and the standard wish. With both figures in several tabs the game
     * numbers the tabs, and it only has pictures for the first three.
     */
    public static _GetBeyondGachaInfoRsp info(int wishedCatalogue, boolean boy) {
        var list = banners();
        if (list.isEmpty())
            return _GetBeyondGachaInfoRsp.newBuilder()
                    .setRetcode(Retcode.RET_BEYOND_GACHA_SCHEDULE_INVALID_VALUE)
                    .build();
        var shown = new ArrayList<_BeyondGachaInfo>();
        for (var banner : list) {
            if (banner.getScheduleId() != STANDARD_SCHEDULE
                    && FOR_BOYS.contains(banner.getScheduleId()) != boy) continue;
            var pool = BeyondGachaSystem.pools().event().get(banner.getScheduleId());
            if (pool == null) {
                var catalogues = List.of(featured(2, BeyondGachaSystem.outfitCatalogues()));
                shown.add(
                        banner.toBuilder()
                                .addAllUpInfoList(catalogues)
                                .addAllDisplayInfoList(catalogues)
                                .setWishInfo(wishInfo(wishedCatalogue))
                                .build());
                continue;
            }
            // The featured prizes: the 5-star outfit, then the 4-star sets.
            var ups =
                    List.of(
                            featured(1, List.of(pool.outfit())), featured(2, pool.fourStar()));
            shown.add(
                    banner.toBuilder().addAllUpInfoList(ups).addAllDisplayInfoList(ups).build());
        }
        return _GetBeyondGachaInfoRsp.newBuilder()
                .setVerifyCode(VERIFY_CODE)
                .setGachaTypeState(BeyondGachaTypeState.newBuilder().setBeyondGachaType(STANDARD))
                .addAllBeyondGachaInfoList(shown)
                .build();
    }
}
