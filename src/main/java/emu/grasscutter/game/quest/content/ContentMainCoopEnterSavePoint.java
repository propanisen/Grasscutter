package emu.grasscutter.game.quest.content;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.GameQuest;
import emu.grasscutter.game.quest.QuestValueContent;
import emu.grasscutter.game.quest.enums.QuestContent;

/** A Hangout Event passed this save point. */
@QuestValueContent(QuestContent.QUEST_CONTENT_MAIN_COOP_ENTER_SAVE_POINT)
public class ContentMainCoopEnterSavePoint extends BaseContent {

    @Override
    public boolean execute(
            GameQuest quest,
            QuestData.QuestContentCondition condition,
            String paramStr,
            int... params) {
        return condition.getParam()[0] == params[0] && condition.getParam()[1] == params[1];
    }
}
