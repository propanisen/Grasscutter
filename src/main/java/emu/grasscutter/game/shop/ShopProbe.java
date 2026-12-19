package emu.grasscutter.game.shop;

import emu.grasscutter.net.proto.ShopGoodsOuterClass.ShopGoods;
import emu.grasscutter.net.proto.ShopOuterClass.Shop;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Test switches for the 7.3 shop fields, set from the console with /shopprobe. Nothing is kept
 * across restarts; with no switch set the shop packets are unchanged.
 */
public final class ShopProbe {
    private ShopProbe() {}

    /** ShopGoods field numbers left out of every goods entry. */
    public static final Set<Integer> GOODS_OMIT = ConcurrentHashMap.newKeySet();
    /** Shop field numbers left out of every shop. */
    public static final Set<Integer> SHOP_OMIT = ConcurrentHashMap.newKeySet();
    /** ShopGoods uint32/bool fields forced to a value on every goods entry. */
    public static final Map<Integer, Long> GOODS_SET = new ConcurrentHashMap<>();
    /**
     * Whether Mora/Primogem/Genesis Crystal prices are also listed as cost items. Off: 7.3 shows
     * the currency fields itself, and the cost items made every price appear twice.
     */
    public static volatile boolean currencyCostItems = false;
    /** Miliastra inventory notify (1976) field numbers left out, to find which list breaks the client. */
    public static final Set<Integer> INVENTORY_OMIT = ConcurrentHashMap.newKeySet();

    /** Miliastra outfit data (26274, per figure) uint32 fields forced to a value. */
    public static final Map<Integer, Long> COSTUME_SET = new ConcurrentHashMap<>();

    public static void set(com.google.protobuf.Message.Builder message, Map<Integer, Long> values) {
        var descriptor = message.getDescriptorForType();
        values.forEach((number, value) -> {
            var field = descriptor.findFieldByNumber(number);
            if (field == null || field.isRepeated()) return;
            switch (field.getJavaType()) {
                case INT -> message.setField(field, value.intValue());
                case LONG -> message.setField(field, value);
                case BOOLEAN -> message.setField(field, value != 0);
                default -> {}
            }
        });
    }

    public static void apply(com.google.protobuf.Message.Builder message, Set<Integer> omit) {
        var descriptor = message.getDescriptorForType();
        for (int number : omit) {
            var field = descriptor.findFieldByNumber(number);
            if (field != null) message.clearField(field);
        }
    }

    static void apply(ShopGoods.Builder goods) {
        var descriptor = ShopGoods.getDescriptor();
        for (int number : GOODS_OMIT) {
            var field = descriptor.findFieldByNumber(number);
            if (field != null) goods.clearField(field);
        }
        GOODS_SET.forEach((number, value) -> {
            var field = descriptor.findFieldByNumber(number);
            if (field == null || field.isRepeated()) return;
            switch (field.getJavaType()) {
                case INT -> goods.setField(field, value.intValue());
                case LONG -> goods.setField(field, value);
                case BOOLEAN -> goods.setField(field, value != 0);
                default -> {}
            }
        });
    }

    public static void apply(Shop.Builder shop) {
        var descriptor = Shop.getDescriptor();
        for (int number : SHOP_OMIT) {
            var field = descriptor.findFieldByNumber(number);
            if (field != null) shop.clearField(field);
        }
    }

    public static String describe() {
        return "goods omit "
                + GOODS_OMIT
                + ", goods set "
                + GOODS_SET
                + ", shop omit "
                + SHOP_OMIT
                + ", inventory omit "
                + INVENTORY_OMIT
                + ", costume set "
                + COSTUME_SET
                + ", currency cost items "
                + (currencyCostItems ? "on" : "off");
    }
}
