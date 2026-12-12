package emu.grasscutter.data;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class OrderChain37TableTest {
    @Test
    void paimonsRemarkAtMarjoriesShopStartsWithTheQuest() {
        var entries = RestoredAcceptConditions.read(RestoredAcceptConditions.ORDER_CHAIN_3_7);
        var remark = entries.stream().filter(e -> e.subId == 2050402).findFirst().orElseThrow();
        assertEquals(2050401, remark.after);
        assertTrue(RestoredAcceptConditions.names(remark));
        assertTrue(
                remark.acceptCond.stream()
                        .noneMatch(c -> c.getParam().length > 0 && c.getParam()[0] == 2050401));
    }
}
