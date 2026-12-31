package emu.grasscutter.server.packet.send;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ShopRefreshZoneTest {
    @Test
    void onlyAnotherHourOfTheSameChangeIsMoved() {
        int day = 24 * 3600, next = 1798772400;
        assertTrue(PacketGetShopRsp.isShifted(next - 7 * 3600, next));
        assertFalse(PacketGetShopRsp.isShifted(next, next));
        // Goods that come every few days: the next one after this is whole days away.
        assertFalse(PacketGetShopRsp.isShifted(next - day, next));
        assertFalse(PacketGetShopRsp.isShifted(next - 2 * day, next));
    }
}
