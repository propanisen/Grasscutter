package emu.grasscutter.data.excels.quest;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.binout.MainQuestData;
import emu.grasscutter.game.quest.enums.QuestContent;
import org.junit.jupiter.api.Test;

/** The 7.2 and 7.3 QuestExcel rows have no finish or fail conditions; BinOutput has them. */
final class QuestBinConditionFallbackTest {
    private static final Gson GSON = new Gson();

    @Test
    void emptyExcelConditionsAreTakenFromBinOutput() {
        // 703001, the first step of Act V of Chapter VII, as the 7.3 data has it.
        var excel =
                GSON.fromJson(
                        "{\"subId\":703001,\"mainId\":7030,\"finishCond\":[],\"failCond\":[]}",
                        QuestData.class);
        var bin =
                GSON.fromJson(
                        """
                        {"subId":703001,
                         "finishCond":[{"type":"QUEST_CONTENT_FINISH_PLOT","param":[703001,0]}],
                         "failCond":[{"type":"QUEST_CONTENT_LEAVE_SCENE","param":[3,0]}]}
                        """,
                        MainQuestData.SubQuestData.class);
        excel.applyFrom(bin);

        assertEquals(1, excel.getFinishCond().size());
        assertEquals(QuestContent.QUEST_CONTENT_FINISH_PLOT, excel.getFinishCond().get(0).getType());
        assertArrayEquals(new int[] {703001, 0}, excel.getFinishCond().get(0).getParam());
        assertEquals(QuestContent.QUEST_CONTENT_LEAVE_SCENE, excel.getFailCond().get(0).getType());
    }

    @Test
    void excelConditionsStayWhenPresent() {
        var excel =
                GSON.fromJson(
                        """
                        {"subId":702019,"mainId":7020,
                         "finishCond":[{"type":"QUEST_CONTENT_COMPLETE_TALK","param":[702005,0]}],
                         "failCond":[]}
                        """,
                        QuestData.class);
        var bin =
                GSON.fromJson(
                        """
                        {"subId":702019,
                         "finishCond":[{"type":"QUEST_CONTENT_FINISH_PLOT","param":[1,0]}]}
                        """,
                        MainQuestData.SubQuestData.class);
        excel.applyFrom(bin);

        assertEquals(QuestContent.QUEST_CONTENT_COMPLETE_TALK, excel.getFinishCond().get(0).getType());
        assertTrue(excel.getFailCond().isEmpty());
    }
}
