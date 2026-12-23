package emu.grasscutter.game.quest.conditions;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.QuestValueCond;
import emu.grasscutter.game.quest.enums.QuestCond;

/** A Hangout Event passed a save point; read from the saved run, so it survives a new login. */
@QuestValueCond(QuestCond.QUEST_COND_MAIN_COOP_ENTER_SAVE_POINT)
public class ConditionMainCoopEnterSavePoint extends BaseCondition {

    @Override
    public boolean execute(
            Player owner,
            QuestData questData,
            QuestData.QuestAcceptCondition condition,
            String paramStr,
            int... params) {
        return owner.getHangoutManager()
                .reachedSavePoint(condition.getParam()[0], condition.getParam()[1]);
    }
}
