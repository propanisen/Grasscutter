package emu.grasscutter.data;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SideStepsTableTest {
    @Test
    void nodKraiActSixStartsWithItsVisibleStepAndPlaysTheSideStepsDuringTheFestival() {
        var entries = RestoredAcceptConditions.read(RestoredAcceptConditions.SIDE_STEPS_DERIVED);
        var opening = entries.stream().filter(e -> e.subId == 602701).findFirst().orElseThrow();
        assertEquals(602733, opening.after);
        assertArrayEquals(new int[] {602711, 2}, opening.acceptCond.get(0).getParam());

        var stuck = entries.stream().filter(e -> e.subId == 602731).findFirst().orElseThrow();
        assertEquals(602730, stuck.after);
        assertArrayEquals(new int[] {602703, 2}, stuck.acceptCond.get(0).getParam());

        assertTrue(entries.stream().allMatch(RestoredAcceptConditions::names));
        assertTrue(entries.stream().noneMatch(e -> e.subId == 602702 || e.subId == 602703));
    }
}
