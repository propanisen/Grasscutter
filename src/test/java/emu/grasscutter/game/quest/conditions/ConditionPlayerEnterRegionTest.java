package emu.grasscutter.game.quest.conditions;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.utils.JsonUtils;
import org.junit.jupiter.api.Test;

/** Sumeru world quest 7109801 starts when the player walks into region 830010 of 133104830. */
class ConditionPlayerEnterRegionTest {
    private final ConditionPlayerEnterRegion condition = new ConditionPlayerEnterRegion();
    private final QuestData.QuestAcceptCondition region =
            JsonUtils.decode(
                    """
                    {"type":"QUEST_COND_PLAYER_ENTER_REGION","param":[133104830,830010]}
                    """,
                    QuestData.QuestAcceptCondition.class);

    @Test
    void enteringTheRegionMatches() {
        assertTrue(condition.execute(null, null, region, "", 133104830, 830010));
    }

    @Test
    void anotherRegionOrGroupDoesNotMatch() {
        assertFalse(condition.execute(null, null, region, "", 133104830, 830011));
        assertFalse(condition.execute(null, null, region, "", 133104831, 830010));
        assertFalse(condition.execute(null, null, region, "", 133104830));
    }
}
