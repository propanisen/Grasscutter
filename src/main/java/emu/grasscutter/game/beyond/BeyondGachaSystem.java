package emu.grasscutter.game.beyond;

import com.google.gson.JsonObject;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.proto.BeyondGachaItem._BeyondGachaItem;
import emu.grasscutter.net.proto.BeyondGachaTransferItem._BeyondGachaTransferItem;
import emu.grasscutter.net.proto.ItemParamOuterClass.ItemParam;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import java.io.IOException;
import java.util.*;
import java.util.random.RandomGenerator;

/**
 * Miliastra wishes. The pools come from the resource pack: outfits name how they are obtained and
 * the version they belong to, schematics name what a copy turns into. The rates are not in the
 * data; they are the published ones.
 */
public final class BeyondGachaSystem {
    private BeyondGachaSystem() {}

    public static final int WISH_COST = 160;

    /** Each one makes one event wish 20 % cheaper; used up without asking. */
    public static final int STAR_STAMP = 250002;

    public static final int DISCOUNTED_COST = WISH_COST * 4 / 5;
    /** Pays the event wish. */
    public static final int ARCANE_KEYSTONE = 232;
    /** Pays the standard wish. */
    public static final int GEODE_OF_REPLICATION = 233;
    /** For copies of 3- and 4-star prizes of the event wish. */
    static final int ENGRAVED_SHARD = 234;
    /** For the third and further copies of a 5-star outfit. */
    static final int RADIANT_SHARD = 250001;

    static final int TOP_GUARANTEE = 70;
    /** The chance of the best prize grows from here on. */
    static final int TOP_GROWTH_START = 60;

    private static final double TOP_RATE = 0.006;
    private static final double EVENT_FOUR_STAR_RATE = 0.04;
    private static final int EVENT_FOUR_STAR_GUARANTEE = 10;
    private static final double STANDARD_THREE_STAR_RATE = 0.25;
    private static final int STANDARD_THREE_STAR_GUARANTEE = 5;

    /** One event wish: the outfit, its other colour, and the smaller prizes of its figure. */
    record EventPool(int outfit, int recolour, List<Integer> fourStar, List<Integer> threeStar) {}

    /** A catalogue: the outfits it lets the player make and what making one costs. */
    record Schematic(int id, List<Integer> unlocks, Map<Integer, Integer> cost) {}

    record Pools(Map<Integer, EventPool> event, Map<Integer, List<Schematic>> standard) {}

    private static final class Loaded {
        static final Pools POOLS = load();
    }

    static Pools pools() {
        return Loaded.POOLS;
    }

    private static List<Integer> ids(JsonObject row, String key) {
        var result = new ArrayList<Integer>();
        if (row.has(key)) row.getAsJsonArray(key).forEach(e -> result.add(e.getAsInt()));
        return result;
    }

    private static String text(JsonObject row, String key) {
        return row.has(key) ? row.get(key).getAsString() : "";
    }

    private static String body(JsonObject row) {
        return row.has("JKOKOGCFAKF")
                ? row.getAsJsonArray("JKOKOGCFAKF").get(0).getAsString()
                : "";
    }

    private static Pools load() {
        try {
            var suits = new TreeMap<Integer, JsonObject>();
            for (var element :
                    BeyondItemCatalog.table("BeyondCostumeSuitExcelConfigData.json")) {
                var row = element.getAsJsonObject();
                if (text(row, "CLCLNMHHHIH").equals("GachaPaid"))
                    suits.put(row.get("suitId").getAsInt(), row);
            }
            var threeStar = new HashMap<String, List<Integer>>();
            for (var element : BeyondItemCatalog.table("BeyondCostumeExcelConfigData.json")) {
                var row = element.getAsJsonObject();
                if (text(row, "CLCLNMHHHIH").equals("GachaPaid")
                        && text(row, "NGHBBIBFLBC").equals("Blue"))
                    threeStar
                            .computeIfAbsent(body(row), key -> new ArrayList<>())
                            .add(row.get("costumeId").getAsInt());
            }
            var event = new HashMap<Integer, EventPool>();
            for (var banner : BeyondGachaCatalog.banners()) {
                var suit = suits.get(BeyondGachaCatalog.suitOf(banner.getScheduleId()));
                if (suit == null) continue;
                int outfit = suit.get("suitId").getAsInt();
                String version = text(suit, "LKBBIENCHAF");
                int recolour = 0;
                var fourStar = new ArrayList<Integer>();
                for (var other : suits.entrySet()) {
                    var row = other.getValue();
                    if (!text(row, "LKBBIENCHAF").equals(version) || !body(row).equals(body(suit)))
                        continue;
                    if (text(row, "NGHBBIBFLBC").equals("Purple")) fourStar.add(other.getKey());
                    else if (other.getKey() != outfit) recolour = other.getKey();
                }
                event.put(
                        banner.getScheduleId(),
                        new EventPool(
                                outfit,
                                recolour,
                                List.copyOf(fourStar),
                                List.copyOf(threeStar.getOrDefault(body(suit), List.of()))));
            }
            var standard = new HashMap<Integer, List<Schematic>>();
            for (var element :
                    BeyondItemCatalog.table("BeyondCostumeDrawingExcelConfigData.json")) {
                var row = element.getAsJsonObject();
                int stars =
                        switch (text(row, "NGHBBIBFLBC")) {
                            case "Purple" -> 4;
                            case "Blue" -> 3;
                            default -> 2;
                        };
                var cost = new LinkedHashMap<Integer, Integer>();
                for (var part : text(row, "MDNHHNJIEOO").split(";")) {
                    var pair = part.split(",");
                    if (pair.length == 2)
                        cost.put(Integer.parseInt(pair[0]), Integer.parseInt(pair[1]));
                }
                standard.computeIfAbsent(stars, key -> new ArrayList<>())
                        .add(
                                new Schematic(
                                        row.get("drawingId").getAsInt(),
                                        List.copyOf(ids(row, "BABILFMJJME")),
                                        cost));
            }
            return new Pools(Map.copyOf(event), Map.copyOf(standard));
        } catch (IOException | RuntimeException error) {
            Grasscutter.getLogger().error("Cannot load the Miliastra wish pools", error);
            return new Pools(Map.of(), Map.of());
        }
    }

    /** The best prizes of the standard wish: the catalogues of whole outfits. */
    static List<Integer> outfitCatalogues() {
        return pools().standard().getOrDefault(4, List.of()).stream().map(Schematic::id).toList();
    }

    /** Chooses the outfit catalogue the standard wish gives next. */
    public static Retcode chooseCatalogue(Player player, int schedule, int catalogue) {
        if (schedule != BeyondGachaCatalog.STANDARD_SCHEDULE
                || !outfitCatalogues().contains(catalogue))
            return Retcode.RET_BEYOND_GACHA_SCHEDULE_INVALID;
        player.getBeyondInventory().setWishedCatalogue(catalogue);
        player.save();
        return Retcode.RET_SUCC;
    }

    /** Makes an outfit part or a set from a catalogue the player owns. */
    public static Retcode make(Player player, int catalogue, int outfit) {
        var schematic =
                pools().standard().values().stream()
                        .flatMap(List::stream)
                        .filter(candidate -> candidate.id() == catalogue)
                        .findFirst()
                        .orElse(null);
        if (schematic == null || !schematic.unlocks().contains(outfit)) return Retcode.RET_FAIL;
        synchronized (player) {
            var state = player.getBeyondInventory();
            int copies =
                    state.getDrawings().containsKey(catalogue)
                            ? state.getDrawingCopies().getOrDefault(catalogue, 1)
                            : 0;
            long made =
                    schematic.unlocks().stream()
                            .filter(id -> state.getSuits().containsKey(id)
                                    || state.getCostumes().containsKey(id))
                            .count();
            boolean suit = BeyondItemCatalog.data().suits().containsKey(outfit);
            var owned = suit ? state.getSuits() : state.getCostumes();
            if (made >= copies || owned.containsKey(outfit)) return Retcode.RET_FAIL;
            if (!BeyondInventorySystem.pay(state, schematic.cost(), 1))
                return Retcode.RET_ITEM_COUNT_NOT_ENOUGH;
            int now = (int) (System.currentTimeMillis() / 1000);
            if (suit) BeyondInventorySystem.addSuit(state, outfit, now);
            else owned.put(outfit, now);
        }
        player.save();
        return Retcode.RET_SUCC;
    }

    /** The chance of the best prize for the given wish since the last one, counted from 1. */
    static double topRate(int wish) {
        if (wish >= TOP_GUARANTEE) return 1;
        if (wish <= TOP_GROWTH_START) return TOP_RATE;
        return TOP_RATE
                + (1 - TOP_RATE)
                        * (wish - TOP_GROWTH_START)
                        / (TOP_GUARANTEE - TOP_GROWTH_START);
    }

    /** The stars of the next prize; counts the wishes since the last good ones. */
    static int roll(Map<String, Integer> counters, boolean event, RandomGenerator random) {
        String kind = event ? "event" : "standard";
        int top = counters.merge(kind + "Top", 1, Integer::sum);
        int second = counters.merge(kind + "Second", 1, Integer::sum);
        double value = random.nextDouble();
        double topRate = topRate(top);
        if (value < topRate) {
            counters.put(kind + "Top", 0);
            return event ? 5 : 4;
        }
        if (second >= (event ? EVENT_FOUR_STAR_GUARANTEE : STANDARD_THREE_STAR_GUARANTEE)
                || value
                        < topRate + (event ? EVENT_FOUR_STAR_RATE : STANDARD_THREE_STAR_RATE)) {
            counters.put(kind + "Second", 0);
            return event ? 4 : 3;
        }
        return event ? 3 : 2;
    }

    public static Retcode wish(
            Player player, int schedule, int times, List<_BeyondGachaItem> prizes) {
        return wish(
                player,
                schedule,
                times,
                prizes,
                java.util.concurrent.ThreadLocalRandom.current());
    }

    static Retcode wish(
            Player player,
            int schedule,
            int times,
            List<_BeyondGachaItem> prizes,
            RandomGenerator random) {
        if (times != 1 && times != 10) return Retcode.RET_BEYOND_GACHA_SCHEDULE_INVALID;
        boolean event = schedule != BeyondGachaCatalog.STANDARD_SCHEDULE;
        var pool = pools().event().get(schedule);
        if (event
                ? pool == null || pool.fourStar().isEmpty() || pool.threeStar().isEmpty()
                : pools().standard().size() != 3)
            return Retcode.RET_BEYOND_GACHA_SCHEDULE_INVALID;
        synchronized (player) {
            var state = player.getBeyondInventory();
            if (!BeyondInventorySystem.pay(state, price(state, event, times), 1))
                return Retcode.RET_ITEM_COUNT_NOT_ENOUGH;
            for (int i = 0; i < times; i++) {
                int stars = roll(state.getWishCounters(), event, random);
                prizes.add(
                        event
                                ? eventPrize(state, pool, stars, random)
                                : standardPrize(state, stars, random));
            }
        }
        player.save();
        return Retcode.RET_SUCC;
    }

    static Map<Integer, Integer> price(BeyondInventoryState state, boolean event, int times) {
        if (!event) return Map.of(GEODE_OF_REPLICATION, WISH_COST * times);
        int stamps = Math.min(times, state.getMaterials().getOrDefault(STAR_STAMP, 0));
        int cost = WISH_COST * (times - stamps) + DISCOUNTED_COST * stamps;
        return stamps == 0
                ? Map.of(ARCANE_KEYSTONE, cost)
                : Map.of(ARCANE_KEYSTONE, cost, STAR_STAMP, stamps);
    }

    private static <T> T pick(List<T> values, RandomGenerator random) {
        return values.get(random.nextInt(values.size()));
    }

    private static _BeyondGachaItem eventPrize(
            BeyondInventoryState state, EventPool pool, int stars, RandomGenerator random) {
        int now = (int) (System.currentTimeMillis() / 1000);
        if (stars == 3) {
            int id = pick(pool.threeStar(), random);
            boolean isNew = state.getCostumes().putIfAbsent(id, now) == null;
            return prize(state, id, isNew, Map.of(ENGRAVED_SHARD, 1));
        }
        int id = stars == 4 ? pick(pool.fourStar(), random) : pool.outfit();
        // The second copy of the best outfit is its other colour.
        if (stars == 5 && state.getSuits().containsKey(id) && pool.recolour() != 0
                && !state.getSuits().containsKey(pool.recolour())) id = pool.recolour();
        boolean isNew = BeyondInventorySystem.addSuit(state, id, now);
        return prize(
                state,
                id,
                isNew,
                stars == 5 ? Map.of(RADIANT_SHARD, 1) : Map.of(ENGRAVED_SHARD, 5));
    }

    private static _BeyondGachaItem standardPrize(
            BeyondInventoryState state, int stars, RandomGenerator random) {
        int now = (int) (System.currentTimeMillis() / 1000);
        var candidates = pools().standard().get(stars);
        int wished = stars == 4 ? state.getWishedCatalogue() : 0;
        var schematic =
                candidates.stream()
                        .filter(candidate -> candidate.id() == wished)
                        .findFirst()
                        .orElseGet(() -> pick(candidates, random));
        if (stars == 4) state.setWishedCatalogue(0);
        // A catalogue with an outfit for each figure is kept twice.
        int copies =
                state.getDrawings().containsKey(schematic.id())
                        ? state.getDrawingCopies().getOrDefault(schematic.id(), 1)
                        : 0;
        boolean kept = copies < schematic.unlocks().size();
        if (kept) {
            state.getDrawings().putIfAbsent(schematic.id(), now);
            state.getDrawingCopies().put(schematic.id(), copies + 1);
        }
        int material = stars == 4 ? 250011 : stars == 3 ? 250012 : 250013;
        return prize(state, schematic.id(), kept, Map.of(material, 1));
    }

    private static _BeyondGachaItem prize(
            BeyondInventoryState state, int id, boolean isNew, Map<Integer, Integer> copy) {
        var item =
                _BeyondGachaItem.newBuilder()
                        .setItemParam(ItemParam.newBuilder().setItemId(id).setCount(1))
                        .setIsBeyondGachaItemNew(isNew);
        if (!isNew)
            copy.forEach((material, count) -> {
                state.getMaterials().merge(material, count, Integer::sum);
                item.addTransferItemList(
                        _BeyondGachaTransferItem.newBuilder()
                                .setItemParam(
                                        ItemParam.newBuilder()
                                                .setItemId(material)
                                                .setCount(count)));
            });
        return item.build();
    }
}
