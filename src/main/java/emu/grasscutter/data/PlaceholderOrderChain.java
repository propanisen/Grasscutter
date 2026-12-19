package emu.grasscutter.data;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.binout.MainQuestData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.data.excels.quest.QuestData.QuestAcceptCondition;
import emu.grasscutter.game.quest.enums.LogicType;
import emu.grasscutter.game.quest.enums.QuestCond;
import emu.grasscutter.game.quest.enums.QuestContent;
import emu.grasscutter.game.quest.enums.QuestState;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Chains the steps of quests whose every step waits for "quest 0", by their order.
 *
 * <p>The quest table of the 7.3 resource pack has no start conditions for the quests new in 7.2
 * and 7.3: every step waits for the quest 0 placeholder, and the per-quest files have none either.
 * Snezhnaya Act V (7030) stopped after its first step this way. Derived, not taken from game data:
 * as in the 7.2 data, where most steps start when the step before them in order is finished, each
 * step here starts once the steps of the order before it are finished.
 *
 * <ul>
 *   <li>Steps of the same order start together.
 *   <li>A step that finishes when another quest step reaches a state (703016 finishes with 703002)
 *       follows the steps around it and is not waited for, or the step it watches would wait for
 *       it forever. The same holds for a step with nothing to finish it.
 *   <li>The steps of the first order start with the quest: the one the server starts first, the
 *       others as soon as it runs.
 * </ul>
 *
 * <p>Only quests where every step still waits for quest 0 after all other tables are changed, so
 * real and restored conditions always win. Whether the game plays these steps in this order is
 * not yet tested.
 */
public final class PlaceholderOrderChain {
    private PlaceholderOrderChain() {}

    /** Applies the chain to the loaded quest data; returns how many steps got a condition. */
    public static int apply() {
        int chained = 0;
        for (var main : GameData.getMainQuestDataMap().values()) chained += apply(main);
        Grasscutter.getLogger().debug("Chained {} quest steps by their order.", chained);
        return chained;
    }

    static int apply(MainQuestData main) {
        if (main == null || main.getSubQuests() == null) return 0;
        var steps = new ArrayList<QuestData>();
        for (var sub : main.getSubQuests()) {
            var data = GameData.getQuestDataMap().get(sub.getSubId());
            if (data == null) continue;
            if (!data.waitsForLostQuest()) return 0;
            steps.add(data);
        }
        if (steps.size() < 2) return 0;
        steps.sort(Comparator.comparingInt(QuestData::getOrder).thenComparingInt(QuestData::getId));

        var groups = new TreeMap<Integer, List<QuestData>>();
        for (var step : steps) groups.computeIfAbsent(step.getOrder(), o -> new ArrayList<>()).add(step);

        int chained = 0;
        int first = steps.get(0).getId();
        List<Integer> blockers = List.of();
        boolean firstGroup = true;
        for (var group : groups.values()) {
            for (var step : group) {
                List<QuestAcceptCondition> conditions;
                if (firstGroup) {
                    if (step.getId() == first) continue;
                    conditions = List.of(stateEqual(first, QuestState.QUEST_STATE_UNFINISHED));
                } else {
                    conditions =
                            blockers.stream()
                                    .map(id -> stateEqual(id, QuestState.QUEST_STATE_FINISHED))
                                    .toList();
                }
                if (conditions.isEmpty()) continue;
                var combination = conditions.size() > 1 ? LogicType.LOGIC_AND : LogicType.LOGIC_NONE;
                if (step.restoreAcceptConditions(conditions, combination)) chained++;
            }
            var groupBlockers = group.stream().filter(PlaceholderOrderChain::blocks).map(QuestData::getId).toList();
            if (!groupBlockers.isEmpty()) blockers = groupBlockers;
            else if (firstGroup) blockers = List.of(first);
            firstGroup = false;
        }
        return chained;
    }

    /** Whether the next steps wait for this one: it has its own way to finish. */
    static boolean blocks(QuestData step) {
        var conditions = step.getFinishCond();
        if (conditions == null || conditions.isEmpty()) return false;
        return conditions.stream()
                .filter(Objects::nonNull)
                .noneMatch(c ->
                        c.getType() == QuestContent.QUEST_CONTENT_QUEST_STATE_EQUAL
                                || c.getType() == QuestContent.QUEST_CONTENT_QUEST_STATE_NOT_EQUAL);
    }

    static QuestAcceptCondition stateEqual(int subId, QuestState state) {
        var cond = new QuestAcceptCondition();
        cond.setType(QuestCond.QUEST_COND_STATE_EQUAL);
        cond.setParam(new int[] {subId, state.getValue()});
        return cond;
    }
}
