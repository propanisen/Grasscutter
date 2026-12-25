package emu.grasscutter.game.quest.content;

import static emu.grasscutter.game.quest.enums.QuestContent.QUEST_CONTENT_FISHING_SUCC;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.*;

/** Catch a fish: 2 asks for an ornamental one, 0 and 1 take any. The second value is the spot. */
@QuestValueContent(QUEST_CONTENT_FISHING_SUCC)
public class ContentFishingSucc extends BaseContent {
    @Override
    public boolean execute(
            GameQuest quest,
            QuestData.QuestContentCondition condition,
            String paramStr,
            int... params) {
        int[] wanted = condition.getParam();
        if (wanted[0] == 2 && params[0] != 2) return false;
        return wanted.length < 2 || wanted[1] == 0 || wanted[1] == params[1];
    }
}
