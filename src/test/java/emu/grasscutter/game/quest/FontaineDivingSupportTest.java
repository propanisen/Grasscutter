package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.utils.JsonUtils;
import java.util.*;
import org.junit.jupiter.api.Test;

class FontaineDivingSupportTest {
    // Finish conditions of 7466802 as in the 7.2 data.
    private static final String STEP =
            """
            {"id":7466802,"mainId":74668,"finishCond":[
              {"type":"QUEST_CONTENT_UNLOCK_TRANS_POINT","param":[3,770]},
              {"type":"QUEST_CONTENT_UNLOCK_TRANS_POINT","param":[3,771]},
              {"type":"QUEST_CONTENT_UNLOCK_TRANS_POINT","param":[3,772]},
              {"type":"QUEST_CONTENT_UNLOCK_ANY_TRANS_POINT","param":[3,0],
               "param_str":"814,815,922,923,1121"}]}
            """;

    private static QuestData step() {
        return JsonUtils.decode(STEP, QuestData.class);
    }

    @Test
    void readsTheEightFontaineStatues() {
        assertEquals(
                Map.of(3, Set.of(770, 771, 772, 814, 815, 922, 923, 1121)),
                FontaineDivingSupport.statues(step()));
    }

    @Test
    void startsOnceAnyStatueIsUnlocked() {
        var statues = FontaineDivingSupport.statues(step());
        assertTrue(FontaineDivingSupport.anyUnlocked(statues, Map.of(3, Set.of(1, 2, 1121))));
        assertTrue(FontaineDivingSupport.anyUnlocked(statues, Map.of(3, Set.of(771))));
        assertFalse(FontaineDivingSupport.anyUnlocked(statues, Map.of(3, Set.of(1, 2, 3))));
        assertFalse(FontaineDivingSupport.anyUnlocked(statues, Map.of(5, Set.of(770))));
        assertFalse(FontaineDivingSupport.anyUnlocked(statues, null));
    }

    @Test
    void noStepNoStatues() {
        assertTrue(FontaineDivingSupport.statues(null).isEmpty());
    }
}
