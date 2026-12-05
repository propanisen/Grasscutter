package emu.grasscutter.game.quest.conditions;

import static emu.grasscutter.game.quest.enums.QuestCond.QUEST_COND_PLAYER_ENTER_REGION;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.QuestValueCond;

/**
 * The player walked into a region of a scene group: param 0 is the group, param 1 the region's
 * config id. Sumeru world quests start this way, e.g. 7109801 in region 830010 of group 133104830.
 */
@QuestValueCond(QUEST_COND_PLAYER_ENTER_REGION)
public class ConditionPlayerEnterRegion extends BaseCondition {

    @Override
    public boolean execute(
            Player owner,
            QuestData questData,
            QuestData.QuestAcceptCondition condition,
            String paramStr,
            int... params) {
        int[] expected = condition.getParam();
        return expected != null
                && expected.length >= 2
                && params != null
                && params.length >= 2
                && params[0] == expected[0]
                && params[1] == expected[1];
    }
}
