package emu.grasscutter.game.shop;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.common.ItemParamData;
import emu.grasscutter.data.excels.ItemData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ItemUseAction.ItemUseInt;
import emu.grasscutter.utils.*;
import it.unimi.dsi.fastutil.ints.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Rare items in the gift shop of the Paimon menu: gliders, weapon looks, instruments and other
 * things of past events. A file of the resource pack lists them.
 *
 * <p>The client sorts goods by the rank its own data gives their number, and puts numbers it does
 * not know at the end. The list therefore uses the numbers of long gone event shops.
 */
public final class GiftShop {
    static final String FILE = "Server/gift_shop.json";
    static final int SHOP = 902;

    /** The Blessing of the Welkin Moon as an item. */
    public static final int BLESSING = 1202;

    private static final int NEVER = 2051215200;

    static final class Entry {
        int goodsId;
        int item;
        int primogems;
    }

    private static final IntSet LISTED = new IntOpenHashSet();

    private GiftShop() {}

    static void install(Int2ObjectMap<List<ShopInfo>> shops) {
        var list = shops.computeIfAbsent(SHOP, k -> new ArrayList<>());
        list.removeIf(goods -> LISTED.contains(goods.getGoodsId()));
        LISTED.clear();
        if (!GAME_OPTIONS.giftShop.enabled || GameData.getItemDataMap().isEmpty()) return;
        var taken = new IntOpenHashSet();
        list.forEach(goods -> taken.add(goods.getGoodsId()));
        for (var entry : load(FileUtils.getResourcePath(FILE))) {
            if (!GameData.getItemDataMap().containsKey(entry.item) || !taken.add(entry.goodsId))
                continue;
            list.add(goods(entry));
            LISTED.add(entry.goodsId);
        }
        Grasscutter.getLogger().info("Gift shop: {} rare items", LISTED.size());
    }

    static List<Entry> load(Path file) {
        if (!Files.exists(file)) {
            Grasscutter.getLogger().warn("{} is missing: update the resource pack", FILE);
            return List.of();
        }
        try {
            return JsonUtils.loadToList(file, Entry.class);
        } catch (Exception exception) {
            Grasscutter.getLogger().error("Could not read {}", file, exception);
            return List.of();
        }
    }

    static ShopInfo goods(Entry entry) {
        var options = GAME_OPTIONS.giftShop;
        var goods = new ShopInfo();
        goods.setGoodsId(entry.goodsId);
        goods.setGoodsItem(new ItemParamData(entry.item, 1));
        goods.setCostItemList(new ArrayList<>());
        goods.setMinLevel(1);
        goods.setMaxLevel(99);
        goods.setEndTime(NEVER);
        if (entry.item == BLESSING) {
            goods.setScoin(options.blessingCostMora);
        } else {
            goods.setHcoin(entry.primogems > 0 ? entry.primogems : options.pricePrimogems);
            goods.setBuyLimit(1);
        }
        return goods;
    }

    public static boolean isListed(int goodsId) {
        return LISTED.contains(goodsId);
    }

    /** Whether the player has a rare item already, from here or from anywhere else. */
    public static boolean owns(Player player, int itemId) {
        var item = GameData.getItemDataMap().get(itemId);
        if (item == null || item.getMaterialType() == null) return false;
        return switch (item.getMaterialType()) {
            case MATERIAL_FLYCLOAK -> player.getFlyCloakList().contains(unlocks(item));
            case MATERIAL_NAMECARD -> player.getNameCardList().contains(itemId);
            case MATERIAL_AVATAR_TRACE -> player.getTraceEffectList().contains(unlocks(item));
            case MATERIAL_WEAPON_SKIN -> {
                var skins = WeaponSkinData.skinIdsForItem(itemId);
                yield !skins.isEmpty() && player.getWeaponSkinList().containsAll(skins);
            }
            default -> player.getInventory().getItemById(itemId) != null;
        };
    }

    private static int unlocks(ItemData item) {
        if (item.getItemUseActions() == null) return 0;
        return item.getItemUseActions().stream()
                .filter(ItemUseInt.class::isInstance)
                .mapToInt(action -> ((ItemUseInt) action).getI())
                .findFirst()
                .orElse(0);
    }
}
