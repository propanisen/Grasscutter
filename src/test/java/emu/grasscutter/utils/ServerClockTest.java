package emu.grasscutter.utils;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;
import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.player.WeeklyBossClaimState;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

@ResourceLock("GameData")
class ServerClockTest {
    private final String before = GAME_OPTIONS.serverTimeZone;

    @AfterEach
    void restore() {
        GAME_OPTIONS.serverTimeZone = before;
    }

    @Test
    void theDayChangesAtFourInTheChosenZone() {
        GAME_OPTIONS.serverTimeZone = "UTC+1";
        long early = Instant.parse("2026-12-31T02:59:59Z").getEpochSecond();
        assertEquals(20261230, GameDay.dateKey(early));
        assertEquals(20261231, GameDay.dateKey(early + 1));
        assertEquals(early + 1, GameDay.startOfDay(early + 3600));

        GAME_OPTIONS.serverTimeZone = "Asia/Shanghai";
        assertEquals(20261231, GameDay.dateKey(early));
    }

    @Test
    void shopsAndBossesChangeAtTheSameMoment() {
        GAME_OPTIONS.serverTimeZone = "UTC+1";
        int shop = Utils.getNextTimestampOfThisHourInNextWeek(4, ServerClock.zone(), 1);
        long day = GameDay.nextWeeklyResetTime(Utils.getCurrentSeconds());
        assertEquals(day, shop);
        assertEquals(
                day, WeeklyBossClaimState.weekStart(Instant.ofEpochSecond(shop), ServerClock.zone()));
        assertEquals(4, ZonedDateTime.ofInstant(Instant.ofEpochSecond(shop), ZoneId.of("+1")).getHour());
    }

    @Test
    void anUnknownZoneFallsBack() {
        GAME_OPTIONS.serverTimeZone = "Mondstadt";
        assertEquals(ZoneId.of("Asia/Shanghai"), ServerClock.zone());
        GAME_OPTIONS.serverTimeZone = null;
        assertEquals(ZoneId.of("Asia/Shanghai"), ServerClock.zone());
    }
}
