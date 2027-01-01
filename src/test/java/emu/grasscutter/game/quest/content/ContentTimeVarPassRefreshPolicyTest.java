package emu.grasscutter.game.quest.content;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.utils.GameDay;
import org.junit.jupiter.api.Test;

class ContentTimeVarPassRefreshPolicyTest {
    @Test
    void waitsForTheWeekTheDayOrTheSeconds() {
        long monday = GameDay.weeklyResetTime(1_800_000_000L);
        long next = GameDay.nextWeeklyResetTime(monday);
        assertFalse(ContentTimeVarPassRefreshPolicy.hasPassed(200005, null, monday, next - 1));
        assertTrue(ContentTimeVarPassRefreshPolicy.hasPassed(200005, null, next - 1, next));
        assertFalse(ContentTimeVarPassRefreshPolicy.hasPassed(990210, null, monday, monday + 60));
        assertTrue(ContentTimeVarPassRefreshPolicy.hasPassed(990210, null, monday, monday + 86400));
        assertFalse(ContentTimeVarPassRefreshPolicy.hasPassed(1, "86400", monday, monday + 86399));
        assertTrue(ContentTimeVarPassRefreshPolicy.hasPassed(1, "86400", monday, monday + 86400));
    }
}
