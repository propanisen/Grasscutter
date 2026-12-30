package emu.grasscutter.game.beyond.graph;

import static emu.grasscutter.game.beyond.graph.GraphEntityNodes.*;
import static emu.grasscutter.game.beyond.graph.GraphNodes.*;

import emu.grasscutter.game.beyond.graph.GraphValues.Reference;
import java.util.*;

/** What players and objects carry and leave behind. */
final class GraphBagNodes {
    private static final String ITEM = "item", CURRENCY = "currency", LOOT = "loot ";

    private GraphBagNodes() {}

    static void register() {
        on("IncreaseInventoryItemQuantity", (c, owner) -> add(c, owner, ITEM, c.ref(1), c.integer(2)));
        on(
                "IncreaseInventoryCurrencyQuantity",
                (c, owner) -> add(c, owner, CURRENCY, c.ref(1), c.integer(2)));
        of("GetInventoryItemQuantity", (c, owner) -> count(c, owner, ITEM));
        of("GetInventoryCurrencyQuantity", (c, owner) -> count(c, owner, CURRENCY));
        of("GetAllInventoryBasicItems", (c, owner) -> new LinkedHashMap<Object, Object>(owner.bag(ITEM)));
        of("GetAllInventoryCurrency", (c, owner) -> new LinkedHashMap<Object, Object>(owner.bag(CURRENCY)));
        on(
                "IncreaseMaximumInventoryCapacity",
                (c, owner) -> owner.getCounters().merge("capacity", c.integer(1), Integer::sum));
        of("GetInventoryCapacity", (c, owner) -> GraphEntityNodes.count(owner, "capacity"));

        on(
                "IncreaseLootComponentItemQuantity",
                (c, owner) -> owner.bag(LOOT + ITEM).merge(c.ref(1), c.integer(2), Integer::sum));
        on(
                "IncreaseLootComponentCurrencyQuantity",
                (c, owner) -> owner.bag(LOOT + CURRENCY).merge(c.ref(1), c.integer(2), Integer::sum));
        of("GetLootComponentItemQuantity", (c, owner) -> count(c, owner, LOOT + ITEM));
        of("GetLootComponentCurrencyQuantity", (c, owner) -> count(c, owner, LOOT + CURRENCY));
        of(
                "GetAllItemsFromLootComponent",
                (c, owner) -> new LinkedHashMap<Object, Object>(owner.bag(LOOT + ITEM)));
        of(
                "GetAllCurrencyFromLootComponent",
                (c, owner) -> new LinkedHashMap<Object, Object>(owner.bag(LOOT + CURRENCY)));
        of("GetAllInventoryEquipment", (c, owner) -> new ArrayList<>());
        of("GetAllEquipmentFromLootComponent", (c, owner) -> new ArrayList<>());
    }

    private static int count(GraphCall c, GraphEntity owner, String kind) {
        return owner.bag(kind).getOrDefault(c.ref(1), 0);
    }

    static void add(GraphCall c, GraphEntity owner, String kind, Reference what, int amount) {
        if (what == null) return;
        int before = owner.bag(kind).getOrDefault(what, 0);
        int now = Math.max(0, before + amount);
        if (now == before) return;
        if (now == 0) owner.bag(kind).remove(what);
        else owner.bag(kind).put(what, now);
        if (kind.equals(CURRENCY)) {
            c.machine.raise(
                    owner,
                    "WhenTheQuantityOfInventoryCurrencyChanges",
                    owner,
                    owner.getGuid(),
                    what,
                    now - before);
            return;
        }
        if (before == 0)
            c.machine.raise(owner, "WhenItemIsAddedToInventory", owner, owner.getGuid(), what, now);
        else if (now == 0)
            c.machine.raise(owner, "WhenItemIsLostFromInventory", owner, owner.getGuid(), what, before);
        c.machine.raise(
                owner,
                "WhenTheQuantityOfInventoryItemChanges",
                owner,
                owner.getGuid(),
                what,
                before,
                now,
                0);
    }
}
