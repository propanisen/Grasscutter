package emu.grasscutter.server.packet.send;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;

class HomeLimitedShopTimesTest {
    private static long at(int day, int hour) {
        // December 2026: the 19th is a Saturday, the 21st a Monday.
        return ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, ZoneOffset.UTC).toEpochSecond();
    }

    private static long[] times(int day, int hour) {
        return PacketHomeBasicInfoNotify.shopTimes(
                ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, ZoneOffset.UTC));
    }

    @Test
    void weekdayPointsToNextWeekend() {
        var t = times(23, 12); // Wednesday
        assertEquals(at(26, 4), t[0]);
        assertEquals(at(28, 4), t[1]);
    }

    @Test
    void openShopKeepsCurrentWindow() {
        var t = times(20, 12); // Sunday
        assertEquals(at(19, 4), t[0]);
        assertEquals(at(21, 4), t[1]);
    }

    @Test
    void saturdayBeforeFourIsNotOpenYet() {
        var t = times(19, 3);
        assertEquals(at(19, 4), t[0]);
        assertEquals(at(21, 4), t[1]);
    }

    @Test
    void mondayAtFourIsClosed() {
        var t = times(21, 4);
        assertEquals(at(26, 4), t[0]);
        assertEquals(at(28, 4), t[1]);
    }
}
