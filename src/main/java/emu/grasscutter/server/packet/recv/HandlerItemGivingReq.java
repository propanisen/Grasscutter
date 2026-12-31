package emu.grasscutter.server.packet.recv;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.common.ItemParamData;
import emu.grasscutter.data.excels.giving.GivingData;
import emu.grasscutter.data.excels.giving.GivingData.GiveType;
import emu.grasscutter.game.inventory.Inventory;
import emu.grasscutter.game.inventory.ItemType;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.quest.GadgetGivings;
import emu.grasscutter.game.quest.QuestManager;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.ItemGivingReqOuterClass.ItemGivingReq;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketItemGivingRsp;
import emu.grasscutter.server.packet.send.PacketItemGivingRsp.Mode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntPredicate;

@Opcodes(PacketOpcodes.ItemGivingReq)
public final class HandlerItemGivingReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = ItemGivingReq.parseFrom(payload);
        var player = session.getPlayer();
        if (player == null) return;

        // Run alongside quest transitions so a retry observes updated objective progress.
        QuestManager.eventExecutor.execute(() -> {
            if (session.getState() == GameSession.SessionState.INACTIVE
                    || player.getSession() != session) return;
            int givingId = req.getGivingId();
            var data = GameData.getGivingDataMap().get(givingId);
            var quests = player.getQuestManager();
            var inventory = player.getInventory();
            if (data != null && data.getGiveType() == GiveType.GADGET) {
                int group = GadgetGivings.give(player, data, req);
                session.send(
                        group < 0
                                ? new PacketItemGivingRsp()
                                : new PacketItemGivingRsp(givingId, group));
                return;
            }
            if (givingId <= 0 || data == null || data.getGiveType() != GiveType.QUEST
                    || data.getGivingMethod() == null) {
                session.send(new PacketItemGivingRsp());
                return;
            }
            switch (data.getGivingMethod()) {
                case GIVING_METHOD_EXACT, GIVING_METHOD_FAST -> {
                    boolean success =
                            quests.tryCompleteExactItemGiving(
                                    givingId, () -> submitExactItems(inventory, data, req));
                    session.send(
                            success
                                    ? new PacketItemGivingRsp(givingId, Mode.EXACT_SUCCESS)
                                    : new PacketItemGivingRsp());
                }
                case GIVING_METHOD_GROUP, GIVING_METHOD_VAGUE_GROUP -> {
                    int[] group = {0};
                    boolean success =
                            quests.tryCompleteGroupItemGiving(
                                    givingId,
                                    accepted ->
                                            group[0] =
                                                    submitGroupItems(
                                                            inventory, data, req, accepted));
                    session.send(
                            success
                                    ? new PacketItemGivingRsp(givingId, group[0])
                                    : new PacketItemGivingRsp());
                }
                default -> session.send(new PacketItemGivingRsp());
            }
        });
    }

    /** Takes the exact items of a hand-in, or only checks for them if they stay with the player. */
    public static boolean submitExactItems(
            Inventory inventory, GivingData data, ItemGivingReq req) {
        var costs = data.getExactItems();
        if (costs == null) return false;
        var expected = new HashMap<Integer, Integer>();
        for (var cost : costs) {
            if (cost == null) return false;
            // The authored table pads its fixed-size array with empty entries.
            if (cost.getId() == 0 && cost.getCount() == 0) continue;
            if (!addQuantity(expected, cost.getId(), cost.getCount())) return false;
        }
        if (expected.isEmpty()) return false;

        synchronized (inventory) {
            boolean namesNothing =
                    req.getItemParamListCount() == 0 && req.getItemGuidCountMapCount() == 0;
            boolean fast = data.getGivingMethod() == GivingData.GiveMethod.GIVING_METHOD_FAST;
            if (!(fast && namesNothing) && !expected.equals(requestedItems(inventory, req))) {
                return false;
            }
            return data.isRemoveItem()
                    ? inventory.payItems(costs, 1, ActionReason.ItemGiving)
                    : inventory.canPayItems(costs, 1);
        }
    }

    /**
     * Takes the items of a hand-in where the player picks what to give: as many items as the giving
     * asks for ({@code givingGroupCount}), all from one of its groups.
     *
     * @return The group the items belong to, or 0 when they do not fit or cannot be paid.
     */
    public static int submitGroupItems(Inventory inventory, GivingData data, ItemGivingReq req) {
        return submitGroupItems(inventory, data, req, group -> true);
    }

    private static int submitGroupItems(
            Inventory inventory, GivingData data, ItemGivingReq req, IntPredicate accepted) {
        var groupIds = data.getGivingGroupIds();
        if (groupIds == null) return 0;
        synchronized (inventory) {
            var given = requestedItems(inventory, req);
            if (given == null) return 0;
            long total = given.values().stream().mapToLong(Integer::longValue).sum();
            if (total != Math.max(1, data.getGivingGroupCount())) return 0;

            int groupId = 0;
            for (var id : groupIds) {
                var group = GameData.getGivingGroupDataMap().get((int) id);
                if (accepted.test(id)
                        && group != null
                        && group.getItemIds() != null
                        && group.getItemIds().containsAll(given.keySet())) {
                    groupId = id;
                    break;
                }
            }
            if (groupId == 0) return 0;

            var costs = new ArrayList<ItemParamData>();
            given.forEach((itemId, count) -> costs.add(new ItemParamData(itemId, count)));
            boolean paid =
                    data.isRemoveItem()
                            ? inventory.payItems(costs, 1, ActionReason.ItemGiving)
                            : inventory.canPayItems(costs, 1);
            return paid ? groupId : 0;
        }
    }

    /**
     * The items of the request by item id. The client may name them by id, by inventory guid, or
     * both; with both, they must agree. Null when the request is empty or names items the player
     * does not have.
     */
    public static Map<Integer, Integer> requestedItems(Inventory inventory, ItemGivingReq req) {
        boolean hasItemIds = req.getItemParamListCount() > 0;
        boolean hasGuids = req.getItemGuidCountMapCount() > 0;
        if (!hasItemIds && !hasGuids) return null;

        Map<Integer, Integer> byId = null;
        if (hasItemIds) {
            byId = new HashMap<>();
            for (var item : req.getItemParamListList()) {
                if (!addQuantity(byId, item.getItemId(), item.getCount())) return null;
            }
        }
        if (!hasGuids) return byId;

        var byGuid = new HashMap<Integer, Integer>();
        for (var entry : req.getItemGuidCountMapMap().entrySet()) {
            var item = inventory.getItemByGuid(entry.getKey());
            int count = entry.getValue();
            if (item == null
                    || item.getItemType() != ItemType.ITEM_MATERIAL
                    || item.getCount() < count
                    || inventory.getItemById(item.getItemId()) != item
                    || !addQuantity(byGuid, item.getItemId(), count)) {
                return null;
            }
        }
        if (byId != null && !byId.equals(byGuid)) return null;
        return byGuid;
    }

    private static boolean addQuantity(Map<Integer, Integer> quantities, int itemId, int count) {
        if (itemId <= 0 || count <= 0) return false;
        long total = (long) quantities.getOrDefault(itemId, 0) + count;
        if (total > Integer.MAX_VALUE) return false;
        quantities.put(itemId, (int) total);
        return true;
    }
}
