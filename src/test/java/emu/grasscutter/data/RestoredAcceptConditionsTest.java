package emu.grasscutter.data;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.enums.LogicType;
import emu.grasscutter.game.quest.enums.QuestCond;
import emu.grasscutter.utils.JsonUtils;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Ayaka's Story Quest stopped at step 1200517, whose start condition is lost in the 7.2 data. */
@ExtendWith(ServerResourceFixture.class)
class RestoredAcceptConditionsTest {
    private static final int STEP = 1200517;

    private QuestData previous;

    @AfterEach
    void restore() {
        if (previous == null) GameData.getQuestDataMap().remove(STEP);
        else GameData.getQuestDataMap().put(STEP, previous);
    }

    @Test
    void lostConditionIsReplaced() {
        var quest = install("[0, 3]");

        assertEquals(1, RestoredAcceptConditions.apply(table()));

        var cond = quest.getAcceptCond().get(0);
        assertEquals(QuestCond.QUEST_COND_STATE_EQUAL, cond.getType());
        assertArrayEquals(new int[] {1200507, 3}, cond.getParam());
        assertTrue(
                GameData.getBeginCondQuestMap()
                        .get(
                                QuestData.questConditionKey(
                                        QuestCond.QUEST_COND_STATE_EQUAL, 1200507, ""))
                        .contains(quest));
        var lostKey = QuestData.questConditionKey(QuestCond.QUEST_COND_STATE_EQUAL, 0, "");
        var waitingForZero = GameData.getBeginCondQuestMap().get(lostKey);
        assertTrue(waitingForZero == null || !waitingForZero.contains(quest));
    }

    @Test
    void realConditionIsKept() {
        var quest = install("[1200999, 3]");

        assertEquals(0, RestoredAcceptConditions.apply(table()));
        assertArrayEquals(new int[] {1200999, 3}, quest.getAcceptCond().get(0).getParam());
    }

    @Test
    void bundledTablesAreWellFormed() {
        var ids = new HashSet<Integer>();
        for (var resource :
                new String[] {
                    RestoredAcceptConditions.RESOURCE,
                    RestoredAcceptConditions.RESOURCE_5_0,
                    RestoredAcceptConditions.RESOURCE_6_5
                }) {
            var entries = RestoredAcceptConditions.read(resource);
            assertFalse(entries.isEmpty(), resource);
            for (var entry : entries) {
                // A step is restored from one table only.
                assertTrue(ids.add(entry.subId), "listed twice: " + entry.subId);
                assertNotNull(entry.acceptCondComb, "combination of " + entry.subId);
                assertFalse(entry.acceptCond.isEmpty(), "conditions of " + entry.subId);
                for (var cond : entry.acceptCond) {
                    assertNotNull(cond.getType(), "unknown condition type in " + entry.subId);
                    assertTrue(
                            cond.getParam()[0] != 0
                                    || cond.getType() != QuestCond.QUEST_COND_STATE_EQUAL);
                }
            }
        }
        assertTrue(ids.contains(STEP));
        // The openings Interlude Act III and Sumeru wait for.
        assertTrue(ids.contains(1100801), "Serenitea Pot");
        assertTrue(ids.contains(300012), "Sumeru");
    }

    @Test
    void fillerFromTheOlderDataIsNotACondition() {
        // The 5.0 and 6.5 data hold QUEST_COND_UNKNOWN [0, 0] where they could not name a
        // condition; nothing fulfils it, so Caribert stopped after its first step.
        var filler =
                List.of(
                        JsonUtils.decode(
                                """
                                {"subId":%d,"after":1200999,"acceptCondComb":"LOGIC_NONE",
                                 "acceptCond":[{"type":"QUEST_COND_UNKNOWN","param":[0,0]}]}
                                """
                                        .formatted(STEP),
                                RestoredAcceptConditions.Entry.class));

        var lost = install("[0, 3]");
        assertEquals(0, RestoredAcceptConditions.apply(filler));
        assertEquals(QuestCond.QUEST_COND_STATE_EQUAL, lost.getAcceptCond().get(0).getType());

        var ordered = install("[1200999, 3]");
        assertEquals(0, RestoredAcceptConditions.applyBypass(filler));
        assertArrayEquals(new int[] {1200999, 3}, ordered.getAcceptCond().get(0).getParam());
    }

    @Test
    void orderConditionBehindUnusedStepIsBypassed() {
        var quest = install("[1200999, 3]");

        assertEquals(0, RestoredAcceptConditions.applyBypass(bypass(1200998)));
        assertArrayEquals(new int[] {1200999, 3}, quest.getAcceptCond().get(0).getParam());

        assertEquals(1, RestoredAcceptConditions.applyBypass(bypass(1200999)));
        assertArrayEquals(new int[] {1200507, 3}, quest.getAcceptCond().get(0).getParam());
        var oldKey = QuestData.questConditionKey(QuestCond.QUEST_COND_STATE_EQUAL, 1200999, "");
        var waitingForOld = GameData.getBeginCondQuestMap().get(oldKey);
        assertTrue(waitingForOld == null || !waitingForOld.contains(quest));
    }

    @Test
    void bundledBypassTableIsWellFormed() {
        var ids = new HashSet<Integer>();
        var entries = RestoredAcceptConditions.read(RestoredAcceptConditions.DEAD_STEP_BYPASS);
        assertFalse(entries.isEmpty());
        for (var entry : entries) {
            assertTrue(ids.add(entry.subId), "listed twice: " + entry.subId);
            assertTrue(entry.after > 0, "no step named for " + entry.subId);
            assertFalse(entry.acceptCond.isEmpty(), "conditions of " + entry.subId);
            for (var cond : entry.acceptCond)
                assertNotNull(cond.getType(), "type in " + entry.subId);
        }
        // Kokomi's Story Quest and the Chasm, which Interlude Act III waits for.
        assertTrue(ids.contains(1202106), "Kokomi");
        assertTrue(ids.contains(7104405), "Chasm");
    }

    @Test
    void bundledTalkDeadlockTableIsWellFormed() {
        var ids = new HashSet<Integer>();
        var entries = RestoredAcceptConditions.read(RestoredAcceptConditions.TALK_DEADLOCK);
        assertFalse(entries.isEmpty());
        for (var entry : entries) {
            assertTrue(ids.add(entry.subId), "listed twice: " + entry.subId);
            assertTrue(entry.after > 0, "no step named for " + entry.subId);
            assertFalse(entry.acceptCond.isEmpty(), "conditions of " + entry.subId);
            for (var cond : entry.acceptCond)
                assertNotNull(cond.getType(), "type in " + entry.subId);
        }
        // "Kaeya's Problem": the talk that finishes 46103 needs 46104 running.
        var kaeya = entries.stream().filter(e -> e.subId == 46104).findFirst().orElseThrow();
        assertEquals(46103, kaeya.after);
        assertArrayEquals(new int[] {46109, 3}, kaeya.acceptCond.get(0).getParam());
    }

    private static List<RestoredAcceptConditions.Entry> bypass(int after) {
        return List.of(
                JsonUtils.decode(
                        """
                        {"subId":%d,"after":%d,"acceptCondComb":"LOGIC_NONE",
                         "acceptCond":[{"type":"QUEST_COND_STATE_EQUAL","param":[1200507,3]}]}
                        """
                                .formatted(STEP, after),
                        RestoredAcceptConditions.Entry.class));
    }

    private QuestData install(String condition) {
        var quest =
                JsonUtils.decode(
                        """
                        {"subId":%d,"mainId":12005,"order":9,"finishCond":[],"failCond":[],
                         "beginExec":[],"finishExec":[],"failExec":[],
                         "acceptCond":[{"type":"QUEST_COND_STATE_EQUAL","param":%s}]}
                        """
                                .formatted(STEP, condition),
                        QuestData.class);
        quest.onLoad();
        previous = GameData.getQuestDataMap().put(STEP, quest);
        return quest;
    }

    private static List<RestoredAcceptConditions.Entry> table() {
        var entry =
                JsonUtils.decode(
                        """
                        {"subId":%d,"acceptCondComb":"LOGIC_NONE",
                         "acceptCond":[{"type":"QUEST_COND_STATE_EQUAL","param":[1200507,3]}]}
                        """
                                .formatted(STEP),
                        RestoredAcceptConditions.Entry.class);
        assertEquals(LogicType.LOGIC_NONE, entry.acceptCondComb);
        return List.of(entry);
    }
}
