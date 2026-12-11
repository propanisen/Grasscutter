package emu.grasscutter.data;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.quest.enums.QuestCond;
import java.util.HashSet;
import org.junit.jupiter.api.Test;

/** The derived tables: steps that wait for each other, and steps after a gap in the order. */
class StateDeadlockTableTest {
    @Test
    void everyEntryStartsWhenTheStepItWaitedForRuns() {
        var entries = RestoredAcceptConditions.read(RestoredAcceptConditions.STATE_DEADLOCK_DERIVED);
        assertFalse(entries.isEmpty());
        var seen = new HashSet<Integer>();
        for (var entry : entries) {
            assertTrue(seen.add(entry.subId), "listed twice: " + entry.subId);
            assertNotEquals(entry.subId, entry.after);
            assertEquals(1, entry.acceptCond.size(), "step " + entry.subId);
            var cond = entry.acceptCond.get(0);
            assertEquals(QuestCond.QUEST_COND_STATE_EQUAL, cond.getType());
            assertArrayEquals(new int[] {entry.after, 2}, cond.getParam());
        }
        assertTrue(seen.contains(302901), "Interlude Act III is missing");
    }

    @Test
    void orderGapTableNamesAnEarlierStepOfTheSameQuest() {
        var entries = RestoredAcceptConditions.read(RestoredAcceptConditions.ORDER_GAP_DERIVED);
        assertFalse(entries.isEmpty());
        var seen = new HashSet<Integer>();
        for (var entry : entries) {
            assertTrue(seen.add(entry.subId), "listed twice: " + entry.subId);
            assertTrue(RestoredAcceptConditions.names(entry), "filler in " + entry.subId);
            var cond = entry.acceptCond.get(0);
            assertEquals(QuestCond.QUEST_COND_STATE_EQUAL, cond.getType());
            assertNotEquals(entry.subId, cond.getParam()[0]);
            assertEquals(3, cond.getParam()[1]);
        }
        // Fontaine Act I: 400426 comes after a gap behind 400428.
        var fontaine = entries.stream().filter(e -> e.subId == 400426).findFirst().orElseThrow();
        assertArrayEquals(new int[] {400428, 3}, fontaine.acceptCond.get(0).getParam());
    }

    @Test
    void stepsOfTheSixFiveTableAreLeftOut() {
        var derived = new HashSet<Integer>();
        RestoredAcceptConditions.read(RestoredAcceptConditions.STATE_DEADLOCK_DERIVED)
                .forEach(e -> derived.add(e.subId));
        for (var entry : RestoredAcceptConditions.read(RestoredAcceptConditions.TALK_DEADLOCK)) {
            assertFalse(derived.contains(entry.subId), "also in the 6.5 table: " + entry.subId);
        }
    }
}
