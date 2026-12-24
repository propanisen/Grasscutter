package emu.grasscutter.data;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.enums.QuestExec;
import emu.grasscutter.utils.JsonUtils;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Kaeya's Story Quest waited for a chest that the lost start action of step 46204 spawns. */
@ExtendWith(ServerResourceFixture.class)
class RestoredQuestExecsTest {
    private static final int STEP = 46204;
    private QuestData previous;

    @AfterEach
    void restore() {
        if (previous != null) GameData.getQuestDataMap().put(STEP, previous);
        else GameData.getQuestDataMap().remove(STEP);
    }

    @Test
    void emptyListsGetTheirActionsBack() {
        var quest = install("[]");
        assertEquals(1, RestoredQuestExecs.apply(table()));
        assertEquals(1, quest.getBeginExec().size());
        var exec = quest.getBeginExec().get(0);
        assertEquals(QuestExec.QUEST_EXEC_REFRESH_GROUP_SUITE, exec.getType());
        assertArrayEquals(new String[] {"3", "133004902,2"}, exec.getParam());
        // The finish actions the 7.2 data has stay as they are.
        assertEquals(QuestExec.QUEST_EXEC_NOTIFY_GROUP_LUA, quest.getFinishExec().get(0).getType());
    }

    @Test
    void listsTheDataFillsAreKept() {
        var quest =
                install(
                        """
                        [{"type":"QUEST_EXEC_NOTIFY_GROUP_LUA","param":["3","133002202"]}]\
                        """);
        assertEquals(0, RestoredQuestExecs.apply(table()));
        assertEquals(QuestExec.QUEST_EXEC_NOTIFY_GROUP_LUA, quest.getBeginExec().get(0).getType());
    }

    @Test
    void bundledTableIsWellFormed() {
        var ids = new HashSet<Integer>();
        var entries = RestoredQuestExecs.read(RestoredQuestExecs.RESOURCE);
        assertFalse(entries.isEmpty());
        for (var entry : entries) {
            assertTrue(ids.add(entry.subId), "listed twice: " + entry.subId);
            int lists = 0;
            for (var list :
                    List.of(
                            nonNull(entry.beginExec),
                            nonNull(entry.finishExec),
                            nonNull(entry.failExec))) {
                if (!list.isEmpty()) lists++;
                for (var exec : list) assertNotNull(exec.getType(), "type in " + entry.subId);
            }
            assertTrue(lists > 0, "no actions for " + entry.subId);
        }
        var kaeya = entries.stream().filter(e -> e.subId == STEP).findFirst().orElseThrow();
        assertEquals(QuestExec.QUEST_EXEC_REFRESH_GROUP_SUITE, kaeya.beginExec.get(0).getType());
    }

    @Test
    void nodKraiActSixUnlocksTheEntranceToNightNashaTown() {
        var entries = RestoredQuestExecs.read(RestoredQuestExecs.MANUAL);
        var opening = entries.stream().filter(e -> e.subId == 602701).findFirst().orElseThrow();
        var exec = opening.beginExec.get(0);
        assertEquals(QuestExec.QUEST_EXEC_UNLOCK_POINT, exec.getType());
        assertArrayEquals(new String[] {"3", "1814"}, exec.getParam());
    }

    @Test
    void stepsLoadTheGroupWhoseScriptReportsThem() {
        var ids = new HashSet<Integer>();
        var other = new HashSet<Integer>();
        for (var name : List.of(RestoredQuestExecs.RESOURCE, RestoredQuestExecs.MANUAL))
            for (var entry : RestoredQuestExecs.read(name))
                if (!nonNull(entry.beginExec).isEmpty()) other.add(entry.subId);
        var entries = RestoredQuestExecs.read(RestoredQuestExecs.FROM_SCRIPTS);
        assertFalse(entries.isEmpty());
        for (var entry : entries) {
            assertTrue(ids.add(entry.subId), "listed twice: " + entry.subId);
            assertFalse(other.contains(entry.subId), "in two tables: " + entry.subId);
            var exec = entry.beginExec.get(0);
            assertEquals(QuestExec.QUEST_EXEC_REGISTER_DYNAMIC_GROUP, exec.getType());
            assertEquals(2, exec.getParam().length);
        }
        // The Koholasaurs of the first act of the People of the Springs.
        var fight = entries.stream().filter(e -> e.subId == 1500502).findFirst().orElseThrow();
        assertArrayEquals(new String[] {"3", "133502195"}, fight.beginExec.get(0).getParam());
    }

    private static List<QuestData.QuestExecParam> nonNull(List<QuestData.QuestExecParam> list) {
        return list == null ? List.of() : list;
    }

    private QuestData install(String beginExec) {
        var quest =
                JsonUtils.decode(
                        """
                        {"subId":%d,"mainId":462,"order":4,"finishCond":[],"failCond":[],
                         "acceptCond":[],"beginExec":%s,"failExec":[],
                         "finishExec":[{"type":"QUEST_EXEC_NOTIFY_GROUP_LUA","param":["3","133002202"]}]}
                        """
                                .formatted(STEP, beginExec),
                        QuestData.class);
        quest.onLoad();
        previous = GameData.getQuestDataMap().put(STEP, quest);
        return quest;
    }

    private static List<RestoredQuestExecs.Entry> table() {
        return List.of(
                JsonUtils.decode(
                        """
                        {"subId":%d,
                         "beginExec":[{"type":"QUEST_EXEC_REFRESH_GROUP_SUITE","param":["3","133004902,2"]}],
                         "finishExec":[{"type":"QUEST_EXEC_UNLOCK_POINT","param":["3","1"]}]}
                        """
                                .formatted(STEP),
                        RestoredQuestExecs.Entry.class));
    }
}
