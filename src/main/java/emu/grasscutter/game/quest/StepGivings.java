package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.giving.GivingData.GiveType;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.quest.enums.*;
import emu.grasscutter.utils.*;
import it.unimi.dsi.fastutil.ints.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/**
 * Opens the hand-ins no quest action opens. The client only offers the talk for a hand-in the
 * server has opened, and the resources lack the action for about 140 of them: the quest stood still
 * there. The step that waits for the hand-in opens it instead, when it starts.
 *
 * <p>It also puts the quest items into the bag that the talk or scene before it should have given,
 * where the resources lost that part. {@code Server/quest_hand_in_items.json} in the resource pack
 * names them.
 */
final class StepGivings {
    static final String ITEMS_FILE = "Server/quest_hand_in_items.json";

    /** The items nothing in the resources gives, with the amount the hand-in takes. */
    record LostItems(int givingId, Map<Integer, Integer> items) {}

    private static volatile IntSet openedByData;
    private static volatile Map<Integer, Map<Integer, Integer>> lostItems;

    private StepGivings() {}

    static void onQuestStarted(GameQuest quest) {
        var opened = openedByData;
        if (opened == null)
            openedByData = opened = openedBy(GameData.getQuestDataMap().values());
        var open = quest.getOwner().getPlayerProgress().getItemGivings();
        for (int id : missing(quest.getQuestData(), opened)) {
            var data = GameData.getGivingDataMap().get(id);
            if (data != null && data.getGiveType() == GiveType.QUEST && !open.containsKey(id))
                quest.getOwner().getQuestManager().addGiveItemAction(id);
        }
        giveLostItems(quest);
    }

    private static void giveLostItems(GameQuest quest) {
        if (quest.getState() != QuestState.QUEST_STATE_UNFINISHED) return;
        var lost = lostItems;
        if (lost == null) lostItems = lost = readLostItems(FileUtils.getResourcePath(ITEMS_FILE));
        var inventory = quest.getOwner().getInventory();
        var needed = needed(quest.getQuestData(), quest.getFinishProgressList(), lost);
        synchronized (inventory) {
            needed.forEach(
                    (item, count) -> {
                        int rest = count - inventory.getItemCountById(item);
                        if (rest > 0) inventory.addItem(item, rest, ActionReason.QuestItem);
                    });
        }
    }

    /** The lost items of the hand-ins this step still waits for. */
    static Map<Integer, Integer> needed(
            QuestData step, int[] progress, Map<Integer, Map<Integer, Integer>> lost) {
        var needed = new HashMap<Integer, Integer>();
        if (step == null || step.getFinishCond() == null) return needed;
        for (int i = 0; i < step.getFinishCond().size(); i++) {
            var cond = step.getFinishCond().get(i);
            if (cond == null
                    || cond.getType() != QuestContent.QUEST_CONTENT_FINISH_ITEM_GIVING
                    || cond.getParam() == null
                    || cond.getParam().length == 0
                    || (progress != null && i < progress.length && progress[i] != 0)) continue;
            lost.getOrDefault(cond.getParam()[0], Map.of())
                    .forEach((item, count) -> needed.merge(item, count, Integer::sum));
        }
        return needed;
    }

    static Map<Integer, Map<Integer, Integer>> readLostItems(Path file) {
        if (!Files.isRegularFile(file)) return Map.of();
        try (var in = Files.newBufferedReader(file)) {
            var lost = new HashMap<Integer, Map<Integer, Integer>>();
            for (var entry : JsonUtils.loadToList(in, LostItems.class))
                lost.put(entry.givingId(), entry.items());
            return lost;
        } catch (IOException | RuntimeException e) {
            Grasscutter.getLogger().error("Could not read the quest items in {}", file, e);
            return Map.of();
        }
    }

    /** For the steps that were already waiting before this existed. */
    static void resumeOnLogin(QuestManager manager) {
        for (var main : List.copyOf(manager.getMainQuests().values()))
            for (var quest : List.copyOf(main.getChildQuests().values()))
                if (!main.isFinished() && quest.getState() == QuestState.QUEST_STATE_UNFINISHED)
                    onQuestStarted(quest);
    }

    /** The hand-ins some quest action opens. */
    static IntSet openedBy(Collection<QuestData> steps) {
        var opened = new IntOpenHashSet();
        for (var step : steps)
            for (var execs :
                    Arrays.asList(step.getBeginExec(), step.getFinishExec(), step.getFailExec())) {
                if (execs == null) continue;
                for (var exec : execs)
                    if (exec != null
                            && exec.getType() == QuestExec.QUEST_EXEC_ACTIVE_ITEM_GIVING
                            && exec.getParam() != null
                            && exec.getParam().length > 0
                            && exec.getParam()[0].matches("\\d+"))
                        opened.add(Integer.parseInt(exec.getParam()[0]));
            }
        return opened;
    }

    /** The hand-ins this step waits for that no action opens. */
    static IntSet missing(QuestData step, IntSet opened) {
        var missing = new IntOpenHashSet();
        if (step == null || step.getFinishCond() == null) return missing;
        for (var cond : step.getFinishCond())
            if (cond != null
                    && cond.getType() == QuestContent.QUEST_CONTENT_FINISH_ITEM_GIVING
                    && cond.getParam() != null
                    && cond.getParam().length > 0
                    && cond.getParam()[0] > 0
                    && !opened.contains(cond.getParam()[0])) missing.add(cond.getParam()[0]);
        return missing;
    }
}
