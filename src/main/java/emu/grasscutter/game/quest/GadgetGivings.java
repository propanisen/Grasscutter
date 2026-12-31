package emu.grasscutter.game.quest;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.common.ItemParamData;
import emu.grasscutter.data.excels.giving.GivingData;
import emu.grasscutter.data.excels.giving.GivingData.GiveMethod;
import emu.grasscutter.data.excels.giving.GivingData.GiveType;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.inventory.GameItem;
import emu.grasscutter.game.inventory.InventoryAddPolicy;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.quest.enums.QuestContent;
import emu.grasscutter.net.proto.ItemGivingReqOuterClass.ItemGivingReq;
import emu.grasscutter.scripts.constants.EventType;
import emu.grasscutter.scripts.data.ScriptArgs;
import emu.grasscutter.server.packet.recv.HandlerItemGivingReq;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Items handed in at a device of the world instead of to a character: star projectors, echoing
 * conches and the like. A group script opens the device, and is told what went in or came out. The
 * record belongs to the owner of the world and stays, so the item is still inside after a login.
 */
public final class GadgetGivings {
    private GadgetGivings() {}

    /** Opens a device for its giving. One that already holds an item keeps it. */
    public static boolean open(Player host, int givingId, int groupId, int configId) {
        var data = GameData.getGivingDataMap().get(givingId);
        if (host == null || data == null || data.getGiveType() != GiveType.GADGET) return false;

        synchronized (host.getInventory()) {
            var givings = host.getPlayerProgress().getItemGivings();
            var record = givings.get(givingId);
            if (record != null && record.isFinished() && wasReset(host, record)) {
                if (!giveBack(host, data, record)) return false;
                record = null;
            }
            if (record == null || record.getConfigId() != configId || record.getGroupId() != groupId) {
                record =
                        ItemGiveRecord.builder()
                                .givingId(givingId)
                                .groupId(groupId)
                                .configId(configId)
                                .gadget(true)
                                .givenItems(new HashMap<>())
                                .build();
                synchronized (givings) {
                    givings.put(givingId, record);
                }
                host.save();
            }
        }
        host.getQuestManager().sendGivingRecords();
        return true;
    }

    /** The items inside a device, by item id. */
    public static Map<Integer, Integer> items(Player host, int givingId) {
        var record =
                host == null ? null : host.getPlayerProgress().getItemGivings().get(givingId);
        return record == null || !record.isGadget() || record.getGivenItems() == null
                ? Map.of()
                : record.getGivenItems();
    }

    /**
     * Puts the items of a request into the device.
     *
     * @return The giving group of the items, 0 if the giving has none, or -1 if nothing was taken.
     */
    public static int give(Player player, GivingData data, ItemGivingReq req) {
        int group = 0;
        ItemGiveRecord record;
        synchronized (player.getInventory()) {
            record = player.getPlayerProgress().getItemGivings().get(data.getId());
            if (record == null || !record.isGadget() || record.isFinished()) return -1;
            if (gadgetOf(player, record) == null) return -1;

            var inventory = player.getInventory();
            var given = HandlerItemGivingReq.requestedItems(inventory, req);
            if (data.getGivingMethod() == GiveMethod.GIVING_METHOD_EXACT) {
                if (!HandlerItemGivingReq.submitExactItems(inventory, data, req)) return -1;
            } else {
                group = HandlerItemGivingReq.submitGroupItems(inventory, data, req);
                if (group == 0) return -1;
            }
            record.setGivenItems(new HashMap<>(given));
            record.setLastGroupId(group);
            record.setFinished(true);
            player.save();
        }
        player.getQuestManager().sendGivingRecords();
        player.getQuestManager()
                .queueEvent(QuestContent.QUEST_CONTENT_FINISH_ITEM_GIVING, data.getId(), group);
        notifyScript(player, record, EventType.EVENT_GADGET_GIVING_FINISHED);
        return group;
    }

    /** Takes the items out of the device again. */
    public static boolean takeBack(Player player, int givingId) {
        var data = GameData.getGivingDataMap().get(givingId);
        if (data == null || !data.isTakeBack()) return false;
        ItemGiveRecord record;
        synchronized (player.getInventory()) {
            var givings = player.getPlayerProgress().getItemGivings();
            record = givings.get(givingId);
            if (record == null || !record.isGadget() || !record.isFinished()) return false;
            if (gadgetOf(player, record) == null || !giveBack(player, data, record)) return false;
            synchronized (givings) {
                givings.remove(givingId);
            }
            player.save();
        }
        player.getQuestManager().sendGivingRecords();
        notifyScript(player, record, EventType.EVENT_GADGET_GIVING_TAKEBACK);
        return true;
    }

    private static boolean giveBack(Player player, GivingData data, ItemGiveRecord record) {
        if (!data.isTakeBack() || !data.isRemoveItem()) return true;
        List<GameItem> items =
                record.getGivenItems().entrySet().stream()
                        .map(item -> new ItemParamData(item.getKey(), item.getValue()))
                        .map(item -> new GameItem(item.getId(), item.getCount()))
                        .toList();
        return player.getInventory()
                .addItems(items, ActionReason.ItemGiving, InventoryAddPolicy.ALL_OR_NOTHING)
                .allAccepted();
    }

    /** A device in its first state again holds nothing: its group was set back. */
    private static boolean wasReset(Player host, ItemGiveRecord record) {
        var gadget = gadgetOf(host, record);
        return gadget != null && gadget.getState() == 0;
    }

    private static EntityGadget gadgetOf(Player player, ItemGiveRecord record) {
        var scene = player.getScene();
        return scene != null
                        && scene.getEntityByConfigId(record.getConfigId(), record.getGroupId())
                                instanceof EntityGadget gadget
                ? gadget
                : null;
    }

    private static void notifyScript(Player player, ItemGiveRecord record, int event) {
        player.getScene()
                .getScriptManager()
                .callEvent(
                        new ScriptArgs(
                                        record.getGroupId(),
                                        event,
                                        record.getConfigId(),
                                        record.getGivingId())
                                .setEventSource(record.getConfigId()));
    }
}
