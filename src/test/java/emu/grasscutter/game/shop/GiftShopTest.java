package emu.grasscutter.game.shop;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;
import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.ItemData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.ItemParamOuterClass.ItemParam;
import emu.grasscutter.net.proto.OrderFinishNotifyOuterClass.OrderFinishNotify;
import emu.grasscutter.net.proto.RechargeReqOuterClass.RechargeReq;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.ShopOuterClass.Shop;
import emu.grasscutter.server.packet.send.PacketOrderFinishNotify;
import emu.grasscutter.server.packet.send.PacketWindy;
import emu.grasscutter.utils.JsonUtils;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

final class GiftShopTest {
    private final List<Integer> sent = new ArrayList<>();

    private static final int[] CURRENCIES = {201, 202, 203};
    private final Map<Integer, ItemData> before = new HashMap<>();

    @BeforeEach
    void addCurrencies() {
        for (int id : CURRENCIES) {
            var item =
                    JsonUtils.decode(
                            "{\"id\":" + id + ",\"itemType\":\"ITEM_VIRTUAL\"}", ItemData.class);
            item.onLoad();
            before.put(id, GameData.getItemDataMap().put(id, item));
        }
    }

    @AfterEach
    void removeCurrencies() {
        before.forEach(
                (id, item) -> {
                    if (item == null) GameData.getItemDataMap().remove((int) id);
                    else GameData.getItemDataMap().put((int) id, item);
                });
    }

    private Player player() {
        return new Player() {
            @Override
            public void save() {}

            @Override
            public void sendPacket(BasePacket packet) {
                sent.add(packet.getOpcode());
            }
        };
    }

    @Test
    void theListGivesOnePieceForPrimogems(@TempDir Path folder) throws Exception {
        var file = folder.resolve("gift_shop.json");
        Files.writeString(
                file,
                "[{\"goodsId\": 1, \"item\": 1202}, {\"goodsId\": 2, \"item\": 140010},"
                        + " {\"goodsId\": 3, \"item\": 140011, \"primogems\": 50}]");
        var goods = GiftShop.load(file).stream().map(GiftShop::goods).toList();
        assertEquals(GAME_OPTIONS.giftShop.blessingCostMora, goods.get(0).getScoin());
        assertEquals(0, goods.get(0).getHcoin());
        assertEquals(0, goods.get(0).getBuyLimit());
        assertEquals(GAME_OPTIONS.giftShop.pricePrimogems, goods.get(1).getHcoin());
        assertEquals(1, goods.get(1).getBuyLimit());
        assertEquals(50, goods.get(2).getHcoin());
        assertTrue(GiftShop.load(folder.resolve("missing.json")).isEmpty());
    }

    @Test
    void aTraceEffectIsOwnedOnceItIsUnlocked() {
        var items = GameData.getItemDataMap();
        var trace =
                JsonUtils.decode(
                        """
                        {"id":215021,"itemType":"ITEM_MATERIAL","materialType":"MATERIAL_AVATAR_TRACE",
                        "useOnGain":true,"itemUse":[{"useOp":"ITEM_USE_UNLOCK_AVATAR_TRACE",
                        "useParam":["215021"]}]}
                        """,
                        ItemData.class);
        trace.onLoad();
        var old = items.put(215021, trace);
        try {
            var player = player();
            assertFalse(GiftShop.owns(player, 215021));
            player.addTraceEffect(215021);
            assertTrue(GiftShop.owns(player, 215021));
        } finally {
            if (old == null) items.remove(215021);
            else items.put(215021, old);
        }
    }

    @Test
    void aCrystalPackIsSoldAndAnUnknownOneIsNot() {
        var player = player();
        int before = player.getCrystals();
        CrystalShop.order(player, "ys_glb_primogem6thstall_tier60");
        assertEquals(before, player.getCrystals(), "not enough Mora");
        assertEquals(List.of(PacketOpcodes.RechargeRsp), sent);
        player.setMora(200_000);
        CrystalShop.order(player, "ys_glb_primogem6thstall_tier60");
        assertEquals(0, player.getMora());
        assertEquals(before + 8080, player.getCrystals());
        assertTrue(sent.contains(PacketOpcodes.OrderFinishNotify));
        sent.clear();
        CrystalShop.order(player, "ys_glb_battlepass");
        assertEquals(before + 8080, player.getCrystals());
        assertEquals(List.of(PacketOpcodes.RechargeRsp), sent);
    }

    @Test
    void theBlessingCostsMoraAndIsNotPaidPastItsLimit() {
        var player = player();
        assertEquals(Retcode.RET_SHOP_CONTENT_NOT_MATCH, CrystalShop.buyBlessing(player));
        player.setMora(100_000);
        for (int i = 0; i < 6; i++)
            assertEquals(Retcode.RET_SUCC, CrystalShop.buyBlessing(player));
        assertEquals(180, player.getMoonCardRemainDays());
        assertEquals(40_000, player.getMora());
        assertEquals(Retcode.RET_SHOP_BATCH_BUY_COUNT_LIMIT, CrystalShop.buyBlessing(player));
        assertEquals(40_000, player.getMora());
        assertEquals(GAME_OPTIONS.giftShop.blessingDailyPrimogems, player.getPrimogems());
    }

    @Test
    @SuppressWarnings("unchecked")
    void everyProductHasItsPriceInMora() {
        var data = (Map<String, Object>) CrystalShop.priceList().get("data");
        var prices = new HashMap<Object, Object>();
        for (var tier : (List<Map<String, Object>>) data.get("tiers"))
            prices.put(tier.get("tier_id"), ((List<Map<String, Object>>) tier.get("t_price")).get(0));
        assertEquals("200000", ((Map<String, Object>) prices.get("Tier_1")).get("price"));
        assertEquals("10 000 Mora", ((Map<String, Object>) prices.get("Tier_10")).get("amount_display"));
        assertTrue(prices.keySet().containsAll(CrystalShop.products().values()));
    }

    @Test
    void thePagesListTheirProducts() throws Exception {
        var crystals = Shop.newBuilder();
        CrystalShop.fill(crystals, player(), 903);
        assertEquals(6, crystals.getMcoinProductListCount());
        var recommended = Shop.newBuilder();
        CrystalShop.fill(recommended, player(), 900);
        assertEquals(CrystalShop.BLESSING, recommended.getCardProductList(0).getProductId());
        var request =
                RechargeReq.newBuilder().setMcoinProduct(crystals.getMcoinProductList(0)).build();
        assertFalse(RechargeReq.parseFrom(request.toByteArray()).hasCardProduct());
    }

    @Test
    void theIconScriptIsPartOfTheServer() {
        assertTrue(new PacketWindy("shop_mora_icon").getData().length > 2000);
    }

    @Test
    void theDailyPrimogemsAreGrantedOnce() {
        int before = GAME_OPTIONS.giftShop.blessingDailyPrimogems;
        float rate = GAME_OPTIONS.rates.rewards;
        GAME_OPTIONS.giftShop.blessingDailyPrimogems = 10_000;
        try {
            var player = player();
            GAME_OPTIONS.rates.rewards = 8f;
            player.setMora(10_000);
            player.setPrimogems(16_000);
            assertEquals(Retcode.RET_SUCC, CrystalShop.buyBlessing(player));
            assertEquals(26_000, player.getPrimogems());
        } finally {
            GAME_OPTIONS.giftShop.blessingDailyPrimogems = before;
            GAME_OPTIONS.rates.rewards = rate;
        }
    }

    @Test
    void everyPurchaseHasItsOwnNumber() throws Exception {
        var item = ItemParam.newBuilder().setItemId(203).setCount(60).build();
        var numbers = new HashSet<Integer>();
        for (int i = 0; i < 3; i++) {
            var notify = new PacketOrderFinishNotify(CrystalShop.BLESSING, item, 30);
            numbers.add(OrderFinishNotify.parseFrom(notify.getData()).getOrderId());
        }
        assertEquals(3, numbers.size());
        assertFalse(numbers.contains(0));
    }
}
