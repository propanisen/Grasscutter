package emu.grasscutter.game.shop;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;

import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.net.proto.ItemParamOuterClass.ItemParam;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.ShopCardProductOuterClass.ShopCardProduct;
import emu.grasscutter.net.proto.ShopMcoinProductOuterClass.ShopMcoinProduct;
import emu.grasscutter.net.proto.ShopOuterClass.Shop;
import emu.grasscutter.server.packet.send.*;
import java.util.*;

/**
 * The shop pages that cost money in the original game: Genesis Crystals and the Blessing of the
 * Welkin Moon. There is no money here, everything costs Mora.
 *
 * <p>The client asks the web server for the price of each "tier" once, when it learns the products
 * after the login, and shows the pages only then. A purchase never reaches a payment window: it is
 * settled as soon as the client announces it.
 */
public final class CrystalShop {
    private static final String CURRENCY = "MORA";
    private static final int CRYSTALS = 203;
    private static final int CRYSTAL_SHOP = 903;

    /**
     * The "recommended" page has no list of its own: it looks for the Blessing among the products
     * of this shop. The gift shop offers it as an ordinary item, which shows the Mora symbol.
     */
    private static final int RECOMMENDED_SHOP = 900;

    private static final int BLESSING_CRYSTALS = 300;
    private static final int BLESSING_DAYS = 30;

    /** CARD_PRODUCT_TYPE_HCOIN. */
    private static final int CARD_TYPE_PRIMOGEMS = 1;

    /** Not the original tier 5, which one of the packs has, so both can have their own price. */
    private static final String BLESSING_TIER = "Tier_10";

    static final String BLESSING = "ys_glb_blessofmoon_tier5";

    /** ProductMcoinDetailConfigData with the PC client's ids of ProductIdConfigData. */
    record Pack(String id, String tier, int crystals, int bonus) {}

    static final List<Pack> PACKS =
            List.of(
                    new Pack("ys_glb_primogem1ststall_tier1", "Tier_1", 60, 0),
                    new Pack("ys_glb_primogem2ndstall_tier5", "Tier_5", 300, 30),
                    new Pack("ys_glb_primogem3rdstall_tier15", "Tier_15", 980, 110),
                    new Pack("ys_glb_primogem4thstall_tier30", "Tier_30", 1980, 260),
                    new Pack("ys_glb_primogem5thstall_tier50", "Tier_50", 3280, 600),
                    new Pack("ys_glb_primogem6thstall_tier60", "Tier_60", 6480, 1600));

    private CrystalShop() {}

    /** Every product that is offered, with its price tier. */
    public static Map<String, String> products() {
        var options = GAME_OPTIONS.giftShop;
        var products = new LinkedHashMap<String, String>();
        if (options.crystals) PACKS.forEach(pack -> products.put(pack.id(), pack.tier()));
        if (options.enabled) products.put(BLESSING, BLESSING_TIER);
        return products;
    }

    public static void fill(Shop.Builder shop, Player player, int shopType) {
        if (!isKnownClient(player)) return;
        var options = GAME_OPTIONS.giftShop;
        if (shopType == CRYSTAL_SHOP && options.crystals) {
            for (var pack : PACKS) {
                shop.addMcoinProductList(
                        ShopMcoinProduct.newBuilder()
                                .setProductId(pack.id())
                                .setPriceTier(pack.tier())
                                .setMcoinBase(pack.crystals())
                                .setMcoinNonFirst(pack.bonus())
                                .setBoughtNum(1));
            }
        }
        if (shopType == RECOMMENDED_SHOP && options.enabled) {
            shop.addCardProductList(
                    ShopCardProduct.newBuilder()
                            .setProductId(BLESSING)
                            .setPriceTier(BLESSING_TIER)
                            .setMcoinBase(BLESSING_CRYSTALS)
                            .setHcoinPerDay(options.blessingDailyPrimogems)
                            .setDays(BLESSING_DAYS)
                            .setRemainRewardDays(player.getMoonCardRemainDays())
                            .setCardProductType(CARD_TYPE_PRIMOGEMS));
        }
    }

    /** Android has products of its own; without a price the client would wait on the page forever. */
    public static boolean isKnownClient(Player player) {
        return player.getSession() == null || !player.getSession().isMobile();
    }

    static int moraOf(Pack pack) {
        int[] mora = GAME_OPTIONS.giftShop.crystalCostMora;
        int index = PACKS.indexOf(pack);
        return mora != null && index < mora.length ? Math.max(0, mora[index]) : 0;
    }

    /** The answer to the client's question for the prices. They are texts, in hundredths. */
    public static Map<String, Object> priceList() {
        var tiers = new ArrayList<Map<String, Object>>();
        PACKS.forEach(pack -> tiers.add(tier(pack.tier(), moraOf(pack))));
        tiers.add(tier(BLESSING_TIER, GAME_OPTIONS.giftShop.blessingCostMora));
        return Map.of(
                "retcode",
                0,
                "message",
                "OK",
                "data",
                Map.of("suggest_currency", CURRENCY, "price_tier_version", "1", "tiers", tiers));
    }

    /**
     * The client reads the first entry of the list of prices. "amount_display" is the text on the
     * button, "price" has to fit into an int.
     */
    private static Map<String, Object> tier(String id, int mora) {
        return Map.of(
                "tier_id",
                id,
                "t_price",
                List.of(
                        Map.of(
                                "price",
                                String.valueOf(Math.min(Integer.MAX_VALUE, mora * 100L)),
                                "amount_display",
                                String.format(Locale.US, "%,d Mora", mora).replace(',', ' '),
                                "currency",
                                CURRENCY,
                                "country",
                                "",
                                "symbol",
                                "")));
    }

    public static void order(Player player, String productId) {
        var options = GAME_OPTIONS.giftShop;
        var result = Retcode.RET_PRODUCT_NOT_EXIST;
        int crystals = BLESSING_CRYSTALS;
        if (BLESSING.equals(productId)) {
            if (options.enabled) result = buyBlessing(player, null);
        } else if (options.crystals) {
            for (var pack : PACKS) {
                if (!pack.id().equals(productId)) continue;
                crystals = pack.crystals() + pack.bonus();
                result = buyCrystals(player, crystals, moraOf(pack));
            }
        }
        if (result == Retcode.RET_SUCC) finish(player, productId, crystals);
        else player.sendPacket(new PacketRechargeRsp(productId, result));
    }

    /**
     * The client writes these prices as text, so a script puts the Mora icon there until the game is
     * closed. The source is tools/shop-mora-icon, it belongs to the 7.3.0 Windows client.
     */
    public static void showMoraIcon(Player player) {
        if (!player.getSession().isMobile() && !products().isEmpty())
            player.sendPacket(new PacketWindy("shop_mora_icon"));
    }

    private static Retcode buyCrystals(Player player, int crystals, int mora) {
        var bag = player.getInventory();
        synchronized (bag) {
            if ((long) player.getCrystals() + crystals > Integer.MAX_VALUE)
                return Retcode.RET_ITEM_EXCEED_LIMIT;
            if (mora > 0 && !bag.payItem(202, mora)) return Retcode.RET_SHOP_CONTENT_NOT_MATCH;
            // Without a reason: PacketOrderFinishNotify shows what was bought. With a second window on
            // top of it a controller cannot close either.
            bag.addItem(CRYSTALS, crystals);
            return Retcode.RET_SUCC;
        }
    }

    /** Pays for and starts (or extends) the Blessing. Nothing is paid when it cannot be extended. */
    public static Retcode buyBlessing(Player player) {
        return buyBlessing(player, ActionReason.BlessingRedeemReward);
    }

    private static Retcode buyBlessing(Player player, ActionReason shownAs) {
        int mora = GAME_OPTIONS.giftShop.blessingCostMora;
        var bag = player.getInventory();
        synchronized (bag) {
            if (!player.canExtendMoonCard()) return Retcode.RET_SHOP_BATCH_BUY_COUNT_LIMIT;
            if (mora > 0 && !bag.payItem(202, mora)) return Retcode.RET_SHOP_CONTENT_NOT_MATCH;
            if (player.rechargeMoonCard(shownAs)) return Retcode.RET_SUCC;
            if (mora > 0) player.setMora(player.getMora() + mora);
            return Retcode.RET_SVR_ERROR;
        }
    }

    private static void finish(Player player, String productId, int crystals) {
        // The client waits for this answer with the controller switched off.
        player.sendPacket(new PacketRechargeRsp(productId, Retcode.RET_ORDER_FINISHED));
        player.sendPacket(
                new PacketOrderFinishNotify(
                        productId,
                        ItemParam.newBuilder().setItemId(CRYSTALS).setCount(crystals).build(),
                        player.getMoonCardRemainDays()));
    }
}
