package emu.grasscutter.game.beyond;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.inventory.GameItem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.net.proto.BDCGCFADGKBOuterClass.BDCGCFADGKB;
import emu.grasscutter.net.proto.BHPINMNMLDIOuterClass.BHPINMNMLDI;
import emu.grasscutter.net.proto.BMMLJLLBLFAOuterClass.BMMLJLLBLFA;
import emu.grasscutter.net.proto.BeyondOwnedCostumeInfoOuterClass.BeyondOwnedCostumeInfo;
import emu.grasscutter.net.proto.GMHCCPBEBGBOuterClass.GMHCCPBEBGB;
import emu.grasscutter.net.proto.ItemOuterClass.Item;
import emu.grasscutter.net.proto.KPIHCLPPNAPOuterClass.KPIHCLPPNAP;
import emu.grasscutter.net.proto.PLAMDHLIDCCOuterClass.PLAMDHLIDCC;
import emu.grasscutter.net.proto.BeyondMaterial._BeyondMaterial;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.packet.send.PacketBeyondHallTemplatesNotify;
import emu.grasscutter.server.packet.send.PacketBeyondHallUnlockNotify;
import emu.grasscutter.server.packet.send.PacketBeyondInventoryDataNotify;
import emu.grasscutter.server.packet.send.PacketBeyondStoreItemNotify;
import emu.grasscutter.server.packet.send.PacketBeyondWalletNotify;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class BeyondInventorySystem {
    private BeyondInventorySystem() {}

    public record GrantResult(int definitions, int uniqueUnlocks, long stored, long rejected) {}

    /** Miliastra top-up currency (USE_BYD_MCOIN): the exchange tab turns it into item 232. */
    public static final int MILIASTRA_MCOIN = 231;
    /** The Miliastra currency the other goods cost. */
    public static final int MILIASTRA_COIN = 232;
    public static final int SPECTRAL_CRYSTAL = 241;
    public static final int FESTIVE_CORE = 244;

    /** The currency a Miliastra goods row is paid with. */
    public static int currencyFor(String costType) {
        return "USE_BYD_MCOIN".equals(costType) ? MILIASTRA_MCOIN : MILIASTRA_COIN;
    }

    /**
     * Buys Miliastra goods: pays with the Miliastra currencies and puts the goods into the
     * Miliastra inventory (outfits, faces and poses are unlocked, materials stacked).
     */
    public static Retcode buy(
            Player player, emu.grasscutter.game.shop.ShopInfo goods, int buyCount) {
        var item = BeyondItemCatalog.data().items().get(goods.getGoodsItem().getId());
        boolean currency = BeyondItemCatalog.data().currencies().contains(goods.getGoodsItem().getId());
        if (item == null && !currency)
            return Retcode.RET_SVR_ERROR;
        long count = (long) buyCount * goods.getGoodsItem().getCount();
        synchronized (player) {
            var state = player.getBeyondInventory();
            var materials = state.getMaterials();
            int id = goods.getGoodsItem().getId();
            boolean unlock = item != null && item.useOnGain();
            long total = (long) materials.getOrDefault(id, 0) + count;
            long limit = item == null ? Integer.MAX_VALUE : item.inventoryStackLimit();
            if (!unlock && total > limit)
                return Retcode.RET_ITEM_EXCEED_LIMIT;
            // Paid in Primogems from the normal inventory (see ShopInfo).
            var costs =
                    java.util.List.of(
                            new emu.grasscutter.data.common.ItemParamData(201, goods.getHcoin()));
            var exchange = new java.util.HashMap<Integer, Integer>();
            if (goods.getCostItemList() != null)
                goods.getCostItemList()
                        .forEach(cost -> exchange.merge(cost.getId(), cost.getCount(), Integer::sum));
            if (!canPay(state, exchange, buyCount)
                    || (goods.getHcoin() > 0 && !player.getInventory().payItems(costs, buyCount)))
                return Retcode.RET_SHOP_CONTENT_NOT_MATCH;
            pay(state, exchange, buyCount);
            if (unlock) {
                if (!applyUnlock(state, item, (int) (System.currentTimeMillis() / 1000))) {
                    // Unknown unlock: give the Primogems back.
                    if (goods.getHcoin() > 0)
                        player.getInventory()
                                .addItem(201, goods.getHcoin() * buyCount, ActionReason.Shop);
                    return Retcode.RET_SVR_ERROR;
                }
            } else materials.merge(id, (int) count, Integer::sum);
        }
        player.save();
        sync(player);
        return Retcode.RET_SUCC;
    }

    /** Turns event cores into spectral crystals; what is missing is paid with festive cores. */
    public static Retcode exchangeForCrystals(Player player, int crystals, int cores) {
        if (crystals <= 0 || cores < 0 || cores > crystals) return Retcode.RET_SVR_ERROR;
        return exchange(
                player,
                Map.of(MILIASTRA_MCOIN, cores, FESTIVE_CORE, crystals - cores),
                SPECTRAL_CRYSTAL,
                crystals);
    }

    public static Retcode exchangeForFestiveCores(Player player, int cores) {
        if (cores <= 0) return Retcode.RET_SVR_ERROR;
        return exchange(player, Map.of(MILIASTRA_MCOIN, cores), FESTIVE_CORE, cores);
    }

    private static Retcode exchange(Player player, Map<Integer, Integer> cost, int id, int count) {
        synchronized (player) {
            var materials = player.getBeyondInventory().getMaterials();
            for (var part : cost.entrySet())
                if (materials.getOrDefault(part.getKey(), 0) < part.getValue())
                    return Retcode.RET_ITEM_COUNT_NOT_ENOUGH;
            if ((long) materials.getOrDefault(id, 0) + count > Integer.MAX_VALUE)
                return Retcode.RET_ITEM_EXCEED_LIMIT;
            cost.forEach(
                    (item, amount) -> {
                        if (amount > 0) materials.merge(item, -amount, Integer::sum);
                    });
            materials.merge(id, count, Integer::sum);
        }
        player.save();
        sync(player);
        return Retcode.RET_SUCC;
    }

    /** Shows the player the changed inventory and currencies. */
    public static void sync(Player player) {
        player.sendPacket(new PacketBeyondInventoryDataNotify(player));
        player.sendPacket(new PacketBeyondWalletNotify(player));
        var items = storeItems(player);
        if (!items.isEmpty()) player.sendPacket(new PacketBeyondStoreItemNotify(items));
        var used = usedUpItems(player);
        if (!used.isEmpty()) player.sendPacket(PacketBeyondStoreItemNotify.removed(used));
    }

    /** The game looks for Miliastra materials in the ordinary inventory. */
    public static List<Item> storeItems(Player player) {
        synchronized (player) {
            return sorted(player.getBeyondInventory().getMaterials()).entrySet().stream()
                    .filter(entry -> entry.getValue() > 0)
                    .filter(entry -> BeyondItemCatalog.data().items().containsKey(entry.getKey()))
                    .map(entry ->
                            Item.newBuilder()
                                    .setItemId(entry.getKey())
                                    .setGuid(storeGuid(player, entry.getKey()))
                                    .setBeyondMaterial(
                                            _BeyondMaterial.newBuilder().setCount(entry.getValue()))
                                    .build())
                    .toList();
        }
    }

    private static List<Long> usedUpItems(Player player) {
        synchronized (player) {
            return player.getBeyondInventory().getMaterials().entrySet().stream()
                    .filter(entry -> entry.getValue() <= 0)
                    .filter(entry -> BeyondItemCatalog.data().items().containsKey(entry.getKey()))
                    .map(entry -> storeGuid(player, entry.getKey()))
                    .toList();
        }
    }

    /** One fixed guid for each material, far above those of the ordinary items. */
    private static long storeGuid(Player player, int id) {
        return ((long) player.getUid() << 32) + 0x40000000L + id;
    }

    static boolean canPay(BeyondInventoryState state, Map<Integer, Integer> price, int times) {
        return price.entrySet().stream()
                .allMatch(cost ->
                        state.getMaterials().getOrDefault(cost.getKey(), 0)
                                >= (long) cost.getValue() * times);
    }

    /** Takes the price from the Miliastra inventory, or nothing when it is not enough. */
    static boolean pay(BeyondInventoryState state, Map<Integer, Integer> price, int times) {
        if (!canPay(state, price, times)) return false;
        price.forEach((id, count) -> state.getMaterials().merge(id, -count * times, Integer::sum));
        return true;
    }

    /** A set with its clothes; false when it was owned already. */
    static boolean addSuit(BeyondInventoryState state, int suit, int now) {
        boolean isNew = state.getSuits().putIfAbsent(suit, now) == null;
        for (int piece : BeyondItemCatalog.data().suits().getOrDefault(suit, List.of()))
            state.getCostumes().putIfAbsent(piece, now);
        return isNew;
    }

    /** Whether an id belongs into the Miliastra inventory. */
    public static boolean isMiliastraItem(int id) {
        var catalog = BeyondItemCatalog.data();
        return catalog.items().containsKey(id) || catalog.currencies().contains(id);
    }

    /** Adds one Miliastra item or currency; false when the id is neither. */
    public static boolean grant(Player player, int id, int amount) {
        if (amount <= 0 || !isMiliastraItem(id)) return false;
        grant(player, Map.of(id, amount));
        return true;
    }

    /** Adds several of them, saved and shown once. */
    public static void grant(Player player, Map<Integer, Integer> amounts) {
        amounts.forEach((id, amount) -> store(player, id, amount));
        player.save();
        sync(player);
    }

    private static void store(Player player, int id, int amount) {
        var item = BeyondItemCatalog.data().items().get(id);
        synchronized (player) {
            var state = player.getBeyondInventory();
            int now = (int) (System.currentTimeMillis() / 1000);
            if (item == null || !item.useOnGain() || !applyUnlock(state, item, now)) {
                long limit = item == null ? Integer.MAX_VALUE : item.inventoryStackLimit();
                long total = (long) state.getMaterials().getOrDefault(id, 0) + amount;
                state.getMaterials().put(id, (int) Math.min(limit, total));
            }
        }
    }

    public static GrantResult grantAll(Player player, int amount) {
        if (amount <= 0) throw new IllegalArgumentException("Amount must be positive");
        var catalog = BeyondItemCatalog.data();
        if (catalog.items().isEmpty())
            throw new IllegalStateException("Beyond item resources are unavailable");
        int newUnlocks;
        long stored = 0;
        long rejected = 0;
        synchronized (player) {
            var state = player.getBeyondInventory();
            int before = uniqueCount(state);
            int now = (int) (System.currentTimeMillis() / 1000);
            for (var item : catalog.items().values()) {
                if (item.useOnGain() && applyUnlock(state, item, now)) continue;
                int previous = state.getMaterials().getOrDefault(item.id(), 0);
                int addition =
                        (int)
                                Math.min(
                                        amount,
                                        Math.max(0L, (long) item.inventoryStackLimit() - previous));
                if (addition > 0) state.getMaterials().put(item.id(), previous + addition);
                stored += addition;
                rejected += (long) amount - addition;
            }
            for (int id : catalog.currencies()) {
                int previous = state.getMaterials().getOrDefault(id, 0);
                int addition = (int) Math.min(amount, Integer.MAX_VALUE - (long) previous);
                if (addition > 0) state.getMaterials().put(id, previous + addition);
                stored += addition;
                rejected += (long) amount - addition;
            }
            newUnlocks = uniqueCount(state) - before;
        }
        // The ordinary Beyond selection chest still belongs to the normal inventory. History
        // updates are recorded in memory and persisted by the single save below, not once per item.
        for (int id : catalog.ordinaryMaterials()) {
            var data = GameData.getItemDataMap().get(id);
            if (data == null) {
                rejected += amount;
                continue;
            }
            int count = Math.min(amount, Math.max(0, data.getInventoryStackLimit()));
            if (count > 0
                    && player.getInventory()
                            .addItemWithoutSavingHistory(
                                    new GameItem(data, count), ActionReason.Gm)) {
                stored += count;
                rejected += (long) amount - count;
            } else rejected += amount;
        }
        player.save();
        sync(player);
        player.sendPacket(new PacketBeyondHallTemplatesNotify());
        player.sendPacket(new PacketBeyondHallUnlockNotify());
        return new GrantResult(
                catalog.items().size()
                        + catalog.currencies().size()
                        + catalog.ordinaryMaterials().size(),
                newUnlocks,
                stored,
                rejected);
    }

    private static int uniqueCount(BeyondInventoryState state) {
        return state.getCostumes().size()
                + state.getSuits().size()
                + state.getDrawings().size()
                + state.getPoses().size()
                + state.getEmojis().size()
                + state.getTransferEffects().size()
                + state.getHallThemes().size();
    }

    private static boolean applyUnlock(
            BeyondInventoryState state, BeyondItemCatalog.Item item, int now) {
        if (item.uses().isEmpty()) return false;
        for (var use : item.uses()) {
            var parameters = use.parameters();
            if (parameters.isEmpty()) return false;
            switch (use.operation()) {
                case "BYD_MATERIAL_USE_GAIN_COSTUME" -> {
                    for (int id : parameters)
                        if (BeyondItemCatalog.data().costumes().containsKey(id))
                            state.getCostumes().putIfAbsent(id, now);
                }
                case "BYD_MATERIAL_USE_GAIN_COSTUME_SUIT" -> {
                    for (int id : parameters) {
                        if (!BeyondItemCatalog.data().suits().containsKey(id)) return false;
                        addSuit(state, id, now);
                    }
                }
                case "BYD_MATERIAL_USE_GAIN_COSTUME_DRAWING" ->
                        parameters.forEach(id -> state.getDrawings().putIfAbsent(id, now));
                case "BYD_MATERIAL_USE_GAIN_POSE" ->
                        parameters.forEach(id -> state.getPoses().putIfAbsent(id, now));
                case "BYD_MATERIAL_USE_GAIN_EMOJI" ->
                        parameters.forEach(id -> state.getEmojis().putIfAbsent(id, now));
                case "BYD_MATERIAL_USE_GAIN_TRANSFER_EFFECT" ->
                        parameters.forEach(id -> state.getTransferEffects().putIfAbsent(id, now));
                case "BYD_MATERIAL_USE_UNLOCK_PRIVATE_HALL" ->
                        state.getHallThemes().addAll(parameters);
                default -> {
                    return false;
                }
            }
        }
        return true;
    }

    public static boolean ownsCostume(
            Player player, int avatarId, int costumeId, boolean clothing) {
        if (player == null) return false;
        var costume = BeyondItemCatalog.data().costumes().get(costumeId);
        String body = avatarId == 10000117 ? "BODY_BOY" : avatarId == 10000118 ? "BODY_GIRL" : "";
        synchronized (player) {
            return costume != null
                    && !body.isEmpty()
                    && costume.clothing() == clothing
                    && (costume.bodies().isEmpty() || costume.bodies().contains(body))
                    && player.getBeyondInventory().getCostumes().containsKey(costumeId);
        }
    }

    public static PLAMDHLIDCC snapshot(Player player) {
        synchronized (player) {
            var state = player.getBeyondInventory();
            var data = PLAMDHLIDCC.newBuilder().putAllNFDNIEOLBOE(state.getMaterials());
            data.setIsRandom(state.isRandomOutfit());
            // Sets bought before 2026-12-29 were stored without their clothes.
            state.getSuits().forEach((suit, time) -> {
                for (int piece : BeyondItemCatalog.data().suits().getOrDefault(suit, List.of()))
                    state.getCostumes().putIfAbsent(piece, time);
            });
            // Starting appearance remains available on accounts that have never run a grant
            // command.
            var costumes = new TreeMap<>(state.getCostumes());
            for (var avatar : player.getAvatars()) {
                var outfit = BeyondAvatarSystem.outfit(avatar);
                if (outfit == null) continue;
                outfit.getCostumeSet()
                        .getPieceInfoList()
                        .forEach(piece -> costumes.putIfAbsent(piece.getCostumeId(), 0));
                outfit.getMakeupSet()
                        .getPieceInfoList()
                        .forEach(piece -> costumes.putIfAbsent(piece.getCostumeId(), 0));
            }
            costumes.forEach((id, time) ->
                    data.addGGLPFPHKDLF(
                            BeyondOwnedCostumeInfo.newBuilder()
                                    .setCostumeId(id)
                                    .setObtainTime(time)));
            sorted(state.getSuits())
                    .forEach((id, time) ->
                            data.addHFEGJAEDANM(
                                    BMMLJLLBLFA
                                            .newBuilder()
                                            .setEEBNPDMBDPF(id)
                                            .setObtainTime(time)));
            sorted(state.getDrawings())
                    .forEach((id, time) ->
                            data.addDEJPKKGFBIB(
                                    BDCGCFADGKB
                                            .newBuilder()
                                            .setDrawingId(id)
                                            .setCount(state.getDrawingCopies().getOrDefault(id, 1))
                                            .setObtainTime(time)));
            sorted(state.getPoses())
                    .forEach((id, time) ->
                            data.addAHKINKOGLJN(
                                    BHPINMNMLDI.newBuilder().setPoseId(id).setObtainTime(time)));
            // 7.3 (as another server): field 444 holds transfer effects {id 1, obtain 14}, field 4 emojis
            // {id 3, obtain 2}; they were the other way round.
            sorted(state.getTransferEffects())
                    .forEach((id, time) ->
                            data.addMMBNDNKGEDD(
                                    KPIHCLPPNAP
                                            .newBuilder()
                                            .setBGLLMEOJFOO(id)
                                            .setObtainTime(time)));
            sorted(state.getEmojis())
                    .forEach((id, time) ->
                            data.addLAINGBDDAIG(
                                    GMHCCPBEBGB
                                            .newBuilder()
                                            .setBIMBAFAEBNC(id)
                                            .setObtainTime(time)));
            return data.build();
        }
    }

    private static Map<Integer, Integer> sorted(Map<Integer, Integer> source) {
        return new TreeMap<>(source);
    }
}
