package emu.grasscutter.data;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.quest.enums.QuestCond;
import java.util.HashSet;
import org.junit.jupiter.api.Test;

class RollbackBranchTableTest {
    @Test
    void snezhnayaActOneGoesOnAfterPaimonIsFreed() {
        var entries =
                RestoredAcceptConditions.read(RestoredAcceptConditions.ROLLBACK_BRANCH_DERIVED);
        var next = entries.stream().filter(e -> e.subId == 701105).findFirst().orElseThrow();
        assertEquals(701139, next.after);
        assertArrayEquals(new int[] {701104, 3}, next.acceptCond.get(0).getParam());
        var branch = entries.stream().filter(e -> e.subId == 701139).findFirst().orElseThrow();
        assertEquals(701104, branch.after);
        assertArrayEquals(new int[] {701104, 4}, branch.acceptCond.get(0).getParam());
    }

    @Test
    void everyEntryNamesARealConditionOnce() {
        var seen = new HashSet<Integer>();
        for (var e :
                RestoredAcceptConditions.read(RestoredAcceptConditions.ROLLBACK_BRANCH_DERIVED)) {
            assertTrue(seen.add(e.subId), "duplicate " + e.subId);
            assertTrue(e.after > 0, "no after for " + e.subId);
            assertTrue(RestoredAcceptConditions.names(e), "filler condition for " + e.subId);
            var only = e.acceptCond.size() == 1 ? e.acceptCond.get(0) : null;
            assertFalse(
                    only != null
                            && only.getType() == QuestCond.QUEST_COND_STATE_EQUAL
                            && only.getParam()[0] == e.after
                            && only.getParam()[1] == 3,
                    "entry for " + e.subId + " changes nothing");
        }
    }
}
