package emu.grasscutter.data;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.quest.enums.QuestCond;
import java.util.HashSet;
import org.junit.jupiter.api.Test;

/** The derived table for steps that wait for each other: each starts once the other one runs. */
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
    void stepsOfTheSixFiveTableAreLeftOut() {
        var derived = new HashSet<Integer>();
        RestoredAcceptConditions.read(RestoredAcceptConditions.STATE_DEADLOCK_DERIVED)
                .forEach(e -> derived.add(e.subId));
        for (var entry : RestoredAcceptConditions.read(RestoredAcceptConditions.TALK_DEADLOCK)) {
            assertFalse(derived.contains(entry.subId), "also in the 6.5 table: " + entry.subId);
        }
    }
}
