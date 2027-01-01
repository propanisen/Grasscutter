package emu.grasscutter.game.managers;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.home.FurnitureMakeSlotItem;
import emu.grasscutter.game.home.GameHome;
import emu.grasscutter.game.inventory.GameItem;
import emu.grasscutter.game.inventory.InventoryAddPolicy;
import emu.grasscutter.game.inventory.InventoryAddResult;
import emu.grasscutter.game.inventory.InventoryGrantBuilder;
import emu.grasscutter.game.player.*;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.props.ItemUseAction.ItemUseUnlockFurnitureFormula;
import emu.grasscutter.net.proto.FurnitureMakeDataOuterClass;
import emu.grasscutter.net.proto.ItemParamOuterClass;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.TakeFurnitureMakeInfoOuterClass.TakeFurnitureMakeInfo;
import emu.grasscutter.server.packet.send.*;
import emu.grasscutter.utils.Utils;
import java.util.*;

public class FurnitureManager extends BasePlayerManager {
    private static final int SPEED_UP_VIAL = 107013;
    private static final int TRUST_EXP = 121;

    public FurnitureManager(Player player) {
        super(player);
    }

    public void onLogin() {
        notifyUnlockFurniture();
        notifyUnlockFurnitureSuite();
    }

    public void notifyUnlockFurniture() {
        player.getSession()
                .send(new PacketUnlockedFurnitureFormulaDataNotify(player.getUnlockedFurniture()));
    }

    public void notifyUnlockFurnitureSuite() {
        player.getSession()
                .send(
                        new PacketUnlockedFurnitureSuiteDataNotify(
                                player.getUnlockedFurnitureSuite()));
    }

    public boolean unlockFurnitureFormula(int id) {
        if (!player.getUnlockedFurniture().add(id)) {
            return false; // Already unlocked!
        }
        notifyUnlockFurniture();
        return true;
    }

    public boolean unlockFurnitureSuite(int id) {
        if (!player.getUnlockedFurnitureSuite().add(id)) {
            return false; // Already unlocked!
        }
        notifyUnlockFurnitureSuite();
        return true;
    }

    public synchronized void startMake(int makeId, int avatarId) {
        var makeData = GameData.getFurnitureMakeConfigDataMap().get(makeId);
        if (makeData == null) {
            player.getSession()
                    .send(
                            new PacketFurnitureMakeStartRsp(
                                    Retcode.RET_FURNITURE_MAKE_CONFIG_ERROR_VALUE, null));
            return;
        }

        int furnitureId = makeData.getFurnitureItemID();
        if (!player.getUnlockedFurniture().contains(furnitureId)
                && requiresBlueprint(furnitureId)) {
            player.getSession()
                    .send(
                            new PacketFurnitureMakeStartRsp(
                                    Retcode.RET_FURNITURE_MAKE_LOCKED_VALUE, null));
            return;
        }

        var home = player.getHome();
        var levelData = home.getLevelData();
        var slots = getMakeSlots(home);
        if (levelData == null || levelData.getFurnitureMakeSlotCount() <= slots.size()) {
            player.getSession()
                    .send(
                            new PacketFurnitureMakeStartRsp(
                                    Retcode.RET_FURNITURE_MAKE_SLOT_FULL_VALUE, null));
            return;
        }

        // pay items first
        if (!player.getInventory().payItems(makeData.getMaterialItems())) {
            player.getSession()
                    .send(
                            new PacketFurnitureMakeStartRsp(
                                    Retcode.RET_HOME_FURNITURE_COUNT_NOT_ENOUGH_VALUE, null));
            return;
        }

        var usedIndices = new HashSet<Integer>();
        slots.forEach(slot -> usedIndices.add(slot.getIndex()));
        int index = 0;
        while (usedIndices.contains(index)) index++;

        var furnitureSlot =
                FurnitureMakeSlotItem.of()
                        .index(index)
                        .avatarId(avatarId)
                        .makeId(makeId)
                        .beginTime(Utils.getCurrentSeconds())
                        .durTime(makeData.getMakeTime())
                        .build();

        // add furniture make task
        slots.add(furnitureSlot);
        player.getSession()
                .send(
                        new PacketFurnitureMakeStartRsp(
                                Retcode.RET_SUCC_VALUE,
                                slots.stream().map(FurnitureMakeSlotItem::toProto).toList()));

        home.save();
    }

    private boolean requiresBlueprint(int furnitureId) {
        return GameData.getItemDataMap().values().stream()
                .map(item -> item.getItemUseActions())
                .filter(Objects::nonNull)
                .flatMap(Collection::stream)
                .anyMatch(action ->
                        action instanceof ItemUseUnlockFurnitureFormula unlock
                                && unlock.getI() == furnitureId);
    }

    private List<FurnitureMakeSlotItem> getMakeSlots(GameHome home) {
        var slots = home.getFurnitureMakeSlotItemList();
        if (slots == null) {
            slots = new ArrayList<>();
            home.setFurnitureMakeSlotItemList(slots);
        }

        // Old saves wrote every order with index 0. Preserve the first owner of each valid index.
        var usedIndices = new HashSet<Integer>();
        var unindexed = new ArrayList<FurnitureMakeSlotItem>();
        for (var slot : slots) {
            if (slot.getIndex() < 0 || !usedIndices.add(slot.getIndex())) {
                unindexed.add(slot);
            }
        }
        int index = 0;
        for (var slot : unindexed) {
            while (usedIndices.contains(index)) index++;
            slot.setIndex(index);
            usedIndices.add(index);
        }
        if (!unindexed.isEmpty()) home.save();
        return slots;
    }

    /** The client asks for each new crafting slot after a trust rank allows it. */
    public void unlockMakeSlot(int slotNum) {
        var levelData = player.getHome().getLevelData();
        int allowed = levelData == null ? 0 : levelData.getFurnitureMakeSlotCount();
        boolean valid = slotNum > 0 && slotNum <= allowed;
        player.sendPacket(
                new PacketFurnitureMakeSlotUnlockRsp(
                        valid ? Retcode.RET_SUCC_VALUE : Retcode.RET_FAIL_VALUE,
                        Math.min(Math.max(slotNum, 0), allowed)));
    }

    public synchronized void queryStatus() {
        var home = player.getHome();
        getMakeSlots(home);
        player.sendPacket(new PacketFurnitureMakeRsp(home));
    }

    public synchronized void take(int index, int makeId, boolean isFastFinish) {
        int retcode = takeOne(index, makeId, isFastFinish);
        boolean taken = retcode == Retcode.RET_SUCC_VALUE;
        player.getSession()
                .send(
                        new PacketTakeFurnitureMakeRsp(
                                retcode,
                                makeId,
                                taken ? List.of(outputOf(makeId)) : null,
                                taken ? slotProtos() : null));
    }

    /** The 7.3 client collects through this request, also for a single furnishing. */
    public synchronized void takeAll(List<TakeFurnitureMakeInfo> requested) {
        var makeIds = new ArrayList<Integer>();
        var output = new ArrayList<ItemParamOuterClass.ItemParam>();
        int failure = Retcode.RET_FURNITURE_MAKE_NO_MAKE_DATA_VALUE;
        for (var info : requested) {
            int retcode = takeOne(info.getIndex(), info.getMakeId(), info.getIsFastFinish());
            if (retcode == Retcode.RET_SUCC_VALUE) {
                makeIds.add(info.getMakeId());
                output.add(outputOf(info.getMakeId()));
            } else {
                failure = retcode;
            }
        }
        player.sendPacket(
                new PacketTakeFurnitureMakeAllRsp(
                        makeIds.isEmpty() ? failure : Retcode.RET_SUCC_VALUE,
                        makeIds,
                        output,
                        slotProtos()));
    }

    /** Stops an unfinished order and gives the materials back. */
    public synchronized void cancel(int index, int makeId) {
        int retcode = cancelOne(index, makeId);
        player.sendPacket(new PacketFurnitureMakeCancelRsp(retcode, makeId, slotProtos()));
    }

    private int cancelOne(int index, int makeId) {
        var makeData = GameData.getFurnitureMakeConfigDataMap().get(makeId);
        if (makeData == null) return Retcode.RET_FURNITURE_MAKE_CONFIG_ERROR_VALUE;
        var home = player.getHome();
        var slots = getMakeSlots(home);
        var slot = findSlot(slots, index, makeId);
        if (slot == null) return Retcode.RET_FURNITURE_MAKE_NO_MAKE_DATA_VALUE;
        if (slot.isFinished()) return Retcode.RET_FURNITURE_MAKE_IS_FINISH_VALUE;

        var refund = new ArrayList<GameItem>();
        for (var material : makeData.getMaterialItems()) {
            if (material.getId() <= 0 || material.getCount() <= 0) continue;
            refund.addAll(
                    InventoryGrantBuilder.create(
                            GameData.getItemDataMap().get(material.getId()),
                            material.getCount(),
                            1));
        }
        var receipt =
                player.getInventory()
                        .addItems(
                                refund,
                                ActionReason.FurnitureMakeCancel,
                                InventoryAddPolicy.ALL_OR_NOTHING,
                                () -> true,
                                () -> {});
        if (!receipt.allAccepted()) return Retcode.RET_FURNITURE_MAKE_ADD_FURNITURE_FAIL_VALUE;
        slots.remove(slot);
        home.save();
        return Retcode.RET_SUCC_VALUE;
    }

    private static FurnitureMakeSlotItem findSlot(
            List<FurnitureMakeSlotItem> slots, int index, int makeId) {
        return slots.stream()
                .filter(x -> x.getIndex() == index && x.getMakeId() == makeId)
                .findFirst()
                .orElse(null);
    }

    private List<FurnitureMakeDataOuterClass.FurnitureMakeData> slotProtos() {
        return getMakeSlots(player.getHome()).stream()
                .map(FurnitureMakeSlotItem::toProto)
                .toList();
    }

    private static ItemParamOuterClass.ItemParam outputOf(int makeId) {
        var makeData = GameData.getFurnitureMakeConfigDataMap().get(makeId);
        return ItemParamOuterClass.ItemParam.newBuilder()
                .setItemId(makeData.getFurnitureItemID())
                .setCount(makeData.getCount())
                .build();
    }

    private int takeOne(int index, int makeId, boolean isFastFinish) {
        var makeData = GameData.getFurnitureMakeConfigDataMap().get(makeId);
        if (makeData == null) {
            return Retcode.RET_FURNITURE_MAKE_CONFIG_ERROR_VALUE;
        }

        var home = player.getHome();
        var slots = getMakeSlots(home);
        var slotItem = findSlot(slots, index, makeId);
        if (slotItem == null) {
            return Retcode.RET_FURNITURE_MAKE_NO_MAKE_DATA_VALUE;
        }

        if (!isFastFinish && !slotItem.isFinished()) {
            return Retcode.RET_FURNITURE_MAKE_UNFINISH_VALUE;
        }

        var rewards = new ArrayList<GameItem>();
        try {
            rewards.addAll(
                    InventoryGrantBuilder.create(
                            GameData.getItemDataMap().get(makeData.getFurnitureItemID()),
                            makeData.getCount(),
                            1));
            // Keep the existing per-craft trust experience rule.
            if (makeData.getExp() > 0) {
                rewards.addAll(
                        InventoryGrantBuilder.create(
                                GameData.getItemDataMap().get(TRUST_EXP), makeData.getExp(), 1));
            }
        } catch (IllegalArgumentException badRecipe) {
            return Retcode.RET_FURNITURE_MAKE_CONFIG_ERROR_VALUE;
        }

        var inventory = player.getInventory();
        var receipt =
                inventory.addItems(
                        rewards,
                        ActionReason.FurnitureMakeTake,
                        InventoryAddPolicy.ALL_OR_NOTHING,
                        () -> !isFastFinish || inventory.payItem(SPEED_UP_VIAL, 1),
                        () -> {});
        if (!receipt.allAccepted()) {
            boolean vialUnavailable =
                    receipt.entries().stream()
                            .anyMatch(entry ->
                                    entry.status()
                                            == InventoryAddResult.Status.AUTHORIZATION_FAILED);
            return vialUnavailable
                    ? Retcode.RET_FURNITURE_MAKE_UNFINISH_VALUE
                    : Retcode.RET_FURNITURE_MAKE_ADD_FURNITURE_FAIL_VALUE;
        }

        slots.remove(slotItem);
        home.save();
        emu.grasscutter.game.battlepass.BattlePassSystem.count(
                player,
                emu.grasscutter.game.props.WatcherTriggerType.TRIGGER_FURNITURE_MAKE,
                0,
                makeData.getCount());
        return Retcode.RET_SUCC_VALUE;
    }
}
