package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.utils.JsonUtils;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ServerResourceFixture.class)
final class GateStepSupportTest {
    private final Map<Integer, QuestData> saved = new HashMap<>();

    /** The first steps of Interlude Act III (main quest 1019), as in the 7.2 data. */
    private static final String[] STEPS = {
        "{subId:101906,mainId:1019,acceptCond:[{type:QUEST_COND_STATE_EQUAL,param:[102510,3]}],"
                + "finishCond:[{type:QUEST_CONTENT_QUEST_STATE_EQUAL,param:[101901,2]}]}",
        "{subId:101907,mainId:1019,acceptCondComb:LOGIC_A_OR_B_OR_ETCAND,"
                + "acceptCond:[{type:QUEST_COND_STATE_EQUAL,param:[102510,3]}],finishCond:[]}",
        "{subId:101901,mainId:1019,acceptCond:[{type:QUEST_COND_STATE_EQUAL,param:[101907,3]}],"
                + "finishCond:[{type:QUEST_CONTENT_FINISH_PLOT,param:[101901,0]}]}",
        // No finish condition, but nothing waits for it either.
        "{subId:999901,mainId:9999,finishCond:[{param:[]}]}"
    };

    @BeforeEach
    void setUp() {
        for (String json : STEPS) {
            var data = JsonUtils.decode(json, QuestData.class);
            saved.put(data.getId(), GameData.getQuestDataMap().put(data.getId(), data));
        }
        GateStepSupport.clearIndex();
    }

    @AfterEach
    void tearDown() {
        saved.forEach((id, old) -> {
            if (old == null) GameData.getQuestDataMap().remove((int) id);
            else GameData.getQuestDataMap().put((int) id, old);
        });
        GateStepSupport.clearIndex();
    }

    private static QuestData quest(int id) {
        return GameData.getQuestDataMap().get(id);
    }

    @Test
    void interludeActThreeRequirementStepIsAGate() {
        assertFalse(GateStepSupport.hasFinishCondition(quest(101907)));
        assertTrue(GateStepSupport.isGateStep(quest(101907)));
    }

    @Test
    void stepsWithAFinishConditionAreNotGates() {
        assertFalse(GateStepSupport.isGateStep(quest(101906)));
        assertFalse(GateStepSupport.isGateStep(quest(101901)));
    }

    @Test
    void stepsNobodyWaitsForAreNotGates() {
        assertFalse(GateStepSupport.hasFinishCondition(quest(999901)));
        assertFalse(GateStepSupport.isGateStep(quest(999901)));
    }
}
