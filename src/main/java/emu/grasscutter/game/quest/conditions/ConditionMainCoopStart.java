package emu.grasscutter.game.quest.conditions;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.QuestValueCond;
import emu.grasscutter.game.quest.enums.QuestCond;

@QuestValueCond(QuestCond.QUEST_COND_MAIN_COOP_START)
public class ConditionMainCoopStart extends BaseCondition {

    /**
     * With a second number the step waits for a save point, as steps 1902303 and 1902304 do for the
     * one that finishes the step before them.
     */
    public static boolean continuesFromSavePoint(QuestData.QuestAcceptCondition condition) {
        return condition.getType() == QuestCond.QUEST_COND_MAIN_COOP_START
                && condition.getParam().length > 1
                && condition.getParam()[1] != 0;
    }

    @Override
    public boolean execute(
            Player owner,
            QuestData questData,
            QuestData.QuestAcceptCondition condition,
            String paramStr,
            int... params) {
        int[] param = condition.getParam();
        if (continuesFromSavePoint(condition))
            return owner.getHangoutManager().reachedSavePoint(param[0], param[1]);
        return param[0] == params[0];
    }
}
