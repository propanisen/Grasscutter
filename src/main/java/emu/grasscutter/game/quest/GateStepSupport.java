package emu.grasscutter.game.quest;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.enums.QuestCond;
import emu.grasscutter.game.quest.enums.QuestState;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;

/**
 * Finishes steps that only open the way for the next step. Such a step has no finish condition, but
 * another step waits for it to be finished, so nothing would ever finish it. In the game data this
 * is Interlude Act III step 101907: its start conditions are the requirements of the act, and step
 * 101901 waits for it to be finished. The 5.0 and 6.5 data have no finish condition for it either,
 * so the step is complete as soon as it starts.
 */
final class GateStepSupport {
    private static volatile IntSet awaitedSteps;

    private GateStepSupport() {}

    static boolean hasFinishCondition(QuestData data) {
        var conditions = data.getFinishCond();
        return conditions != null
                && conditions.stream().anyMatch(c -> c != null && c.getType() != null);
    }

    static boolean isGateStep(QuestData data) {
        return data != null && !hasFinishCondition(data) && awaitedSteps().contains(data.getId());
    }

    /** Finish a gate step that has started; does nothing for any other step. */
    static void finishIfGate(GameQuest quest) {
        if (quest == null
                || quest.getState() != QuestState.QUEST_STATE_UNFINISHED
                || !isGateStep(quest.getQuestData())) return;
        quest.finish();
    }

    /** Forget the index, for tests that change the quest data. */
    static void clearIndex() {
        awaitedSteps = null;
    }

    /** Steps that some other step's start condition waits for to be finished. */
    private static IntSet awaitedSteps() {
        var steps = awaitedSteps;
        if (steps != null) return steps;
        steps = new IntOpenHashSet();
        for (var data : GameData.getQuestDataMap().values()) {
            var conditions = data.getAcceptCond();
            if (conditions == null) continue;
            for (var condition : conditions) {
                if (condition == null) continue;
                var params = condition.getParam();
                if (condition.getType() == QuestCond.QUEST_COND_STATE_EQUAL
                        && params != null
                        && params.length >= 2
                        && params[1] == QuestState.QUEST_STATE_FINISHED.getValue())
                    steps.add(params[0]);
            }
        }
        if (!steps.isEmpty()) awaitedSteps = steps;
        return steps;
    }
}
