package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MainQuestHandoffsTest {
    @Test
    void flameletsLeadsToSmoldering() {
        assertArrayEquals(new int[] {6005}, MainQuestHandoffs.after(6004));
        assertArrayEquals(new int[0], MainQuestHandoffs.after(6005));
    }

    @Test
    void everyEntryNamesItsSource() {
        for (var h : MainQuestHandoffs.read()) {
            assertNotNull(h.source, "handoff " + h.from);
            assertTrue(h.from > 0 && h.to > 0);
        }
    }
}
