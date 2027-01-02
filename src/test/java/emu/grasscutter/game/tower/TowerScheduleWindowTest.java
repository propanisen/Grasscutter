package emu.grasscutter.game.tower;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;
import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.config.ConfigContainer.GameOptions.TowerOptions;
import emu.grasscutter.utils.ServerClock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Date;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.ResourceLock;

@ExtendWith(ServerResourceFixture.class)
@ResourceLock("GameData")
class TowerScheduleWindowTest {
    private TowerOptions originalOptions;
    private String originalTimeZone;
    private TowerSystem tower;
    private TowerScheduleConfig config;

    @BeforeEach
    void configureTower() {
        originalOptions = GAME_OPTIONS.tower;
        originalTimeZone = GAME_OPTIONS.serverTimeZone;
        GAME_OPTIONS.tower = new TowerOptions();
        tower = new TowerSystem(null);
        config = tower.getTowerScheduleConfig();
        assertNotNull(config);
        config.setScheduleStartTime(null);
        config.setNextScheduleChangeTime(null);
    }

    @AfterEach
    void restoreTowerOptions() {
        GAME_OPTIONS.tower = originalOptions;
        GAME_OPTIONS.serverTimeZone = originalTimeZone;
    }

    @Test
    void preservesAnActiveConfiguredWindow() {
        Date start = date(2026, 10, 1, 0, 0);
        Date end = date(2026, 11, 1, 0, 0);
        configureWindow(start, end);

        var window = tower.getScheduleWindow(date(2026, 10, 7, 12, 0));

        assertEquals(start, window.startTime());
        assertEquals(end, window.endTime());
    }

    @Test
    void preservesAConfiguredWindowThatStartsInTheFuture() {
        Date start = date(2026, 10, 15, 0, 0);
        Date end = date(2026, 11, 1, 0, 0);
        configureWindow(start, end);

        var window = tower.getScheduleWindow(date(2026, 10, 7, 12, 0));

        assertEquals(start, window.startTime());
        assertEquals(end, window.endTime());
    }

    @Test
    void missingEitherOrBothEndpointsUsesTheCurrentMonthlyWindow() {
        Date now = date(2026, 10, 7, 12, 0);
        Date start = date(2026, 10, 1, 0, 0);
        Date end = date(2026, 11, 1, 0, 0);

        configureWindow(null, end);
        assertWindow(now, date(2026, 9, 16, 4, 0), date(2026, 10, 16, 4, 0));
        configureWindow(start, null);
        assertWindow(now, date(2026, 9, 16, 4, 0), date(2026, 10, 16, 4, 0));
        configureWindow(null, null);
        assertWindow(now, date(2026, 9, 16, 4, 0), date(2026, 10, 16, 4, 0));
    }

    @Test
    void anExpiredWindowUsesTheCurrentMonthlyWindow() {
        configureWindow(date(2022, 6, 1, 0, 0), date(2022, 6, 30, 0, 0));

        assertWindow(date(2026, 10, 7, 12, 0), date(2026, 9, 16, 4, 0), date(2026, 10, 16, 4, 0));
    }

    @Test
    void aWindowEndingAtNowUsesTheCurrentMonthlyWindow() {
        Date now = date(2026, 10, 7, 12, 0);
        configureWindow(date(2026, 10, 1, 0, 0), now);

        assertWindow(now, date(2026, 9, 16, 4, 0), date(2026, 10, 16, 4, 0));
    }

    @Test
    void equalEndpointsUseTheCurrentMonthlyWindow() {
        Date endpoint = date(2026, 10, 15, 0, 0);
        configureWindow(endpoint, endpoint);

        assertWindow(date(2026, 10, 7, 12, 0), date(2026, 9, 16, 4, 0), date(2026, 10, 16, 4, 0));
    }

    @Test
    void reversedEndpointsUseTheCurrentMonthlyWindow() {
        configureWindow(date(2026, 11, 1, 0, 0), date(2026, 10, 15, 0, 0));

        assertWindow(date(2026, 10, 7, 12, 0), date(2026, 9, 16, 4, 0), date(2026, 10, 16, 4, 0));
    }

    @Test
    void theMinuteBeforeRolloverBelongsToThePreviousDay() {
        GAME_OPTIONS.tower.rotate = true;
        assertWindow(date(2026, 10, 7, 3, 59), date(2026, 10, 6, 4, 0), date(2026, 10, 7, 4, 0));
    }

    @Test
    void rolloverStartsTheNewDailyWindow() {
        GAME_OPTIONS.tower.rotate = true;
        assertWindow(date(2026, 10, 7, 4, 0), date(2026, 10, 7, 4, 0), date(2026, 10, 8, 4, 0));
    }

    @Test
    void aDailyWindowCanCrossTheYearBoundary() {
        GAME_OPTIONS.tower.rotate = true;
        assertWindow(date(2027, 1, 1, 3, 59), date(2026, 12, 31, 4, 0), date(2027, 1, 1, 4, 0));
        assertWindow(date(2027, 1, 1, 4, 0), date(2027, 1, 1, 4, 0), date(2027, 1, 2, 4, 0));
    }

    @Test
    void rotationUsesTheDailyWindowInsteadOfTheStaticConfig() {
        GAME_OPTIONS.tower.rotate = true;
        configureWindow(date(2022, 6, 1, 0, 0), date(2030, 6, 30, 0, 0));

        assertWindow(date(2026, 10, 7, 12, 0), date(2026, 10, 7, 4, 0), date(2026, 10, 8, 4, 0));
    }

    @Test
    void aPinnedScheduleResetsMonthlyEvenWhenRotationIsEnabled() {
        GAME_OPTIONS.tower.scheduleId = 45;
        GAME_OPTIONS.tower.rotate = true;
        configureWindow(date(2022, 6, 1, 0, 0), date(2030, 6, 30, 0, 0));

        assertWindow(date(2026, 10, 7, 12, 0), date(2026, 9, 16, 4, 0), date(2026, 10, 16, 4, 0));
        assertEquals(45, GAME_OPTIONS.tower.scheduleId);
    }

    @Test
    void theShippedWindowOfYearsResetsMonthlyOnTheSixteenth() {
        configureWindow(date(2022, 6, 1, 0, 0), date(2030, 6, 30, 0, 0));

        assertWindow(date(2026, 12, 13, 10, 0), date(2026, 11, 16, 4, 0), date(2026, 12, 16, 4, 0));
        assertWindow(date(2026, 12, 16, 3, 59), date(2026, 11, 16, 4, 0), date(2026, 12, 16, 4, 0));
        assertWindow(date(2026, 12, 16, 4, 0), date(2026, 12, 16, 4, 0), date(2027, 1, 16, 4, 0));
        assertWindow(date(2027, 1, 2, 0, 0), date(2026, 12, 16, 4, 0), date(2027, 1, 16, 4, 0));
    }

    @Test
    void aWeeklyResetOverridesAConfiguredWindowAtTheChosenDayAndHour() {
        configureReset("weeks", 1, "2026-12-28T06:00");
        configureWindow(date(2026, 12, 15, 0, 0), date(2027, 1, 15, 0, 0));
        assertWindow(date(2027, 1, 4, 5, 59), date(2026, 12, 28, 6, 0), date(2027, 1, 4, 6, 0));
        assertWindow(date(2027, 1, 4, 6, 0), date(2027, 1, 4, 6, 0), date(2027, 1, 11, 6, 0));
    }

    @Test
    void configuredCadenceIsTheSameForFixedRotatingAndPinnedLayouts() {
        configureReset("weeks", 2, "2026-12-28T04:00");
        for (boolean rotate : new boolean[] {false, true}) {
            GAME_OPTIONS.tower.rotate = rotate;
            assertWindow(date(2027, 1, 4, 10, 0), date(2026, 12, 28, 4, 0), date(2027, 1, 11, 4, 0));
        }
        GAME_OPTIONS.tower.scheduleId = 45;
        assertWindow(date(2027, 1, 11, 4, 0), date(2027, 1, 11, 4, 0), date(2027, 1, 25, 4, 0));
        assertEquals(45, GAME_OPTIONS.tower.scheduleId);
    }

    @Test
    void blankAnchorUsesStableMondayAndMonthlyDefaults() {
        configureReset("weeks", 1, "");
        assertWindow(date(2027, 1, 4, 3, 59), date(2026, 12, 28, 4, 0), date(2027, 1, 4, 4, 0));
        configureReset("months", 1, "");
        assertWindow(date(2027, 1, 16, 4, 0), date(2027, 1, 16, 4, 0), date(2027, 2, 16, 4, 0));
    }

    @Test
    void hourlyCadenceUsesElapsedTimeAndSupportsMultiDayIntervals() {
        configureReset("hours", 84, "2027-01-01T04:00");
        assertWindow(date(2027, 1, 4, 15, 59), date(2027, 1, 1, 4, 0), date(2027, 1, 4, 16, 0));
        assertWindow(date(2027, 1, 4, 16, 0), date(2027, 1, 4, 16, 0), date(2027, 1, 8, 4, 0));
        var now = date(2027, 1, 5, 12, 0);
        assertEquals(tower.getScheduleWindow(now), new TowerSystem(null).getScheduleWindow(now));
    }

    @Test
    void monthlyCadenceClampsShortMonthsWithoutDrifting() {
        configureReset("months", 1, "2027-01-31T06:30");
        assertWindow(date(2027, 2, 28, 6, 29), date(2027, 1, 31, 6, 30), date(2027, 2, 28, 6, 30));
        assertWindow(date(2027, 2, 28, 6, 30), date(2027, 2, 28, 6, 30), date(2027, 3, 31, 6, 30));
        configureReset("months", 2, "2027-12-31T06:30");
        assertWindow(date(2028, 2, 29, 6, 30), date(2028, 2, 29, 6, 30), date(2028, 4, 30, 6, 30));
    }

    @Test
    void aFutureAnchorKeepsNativeProgressUntilActivation() {
        configureReset("weeks", 2, "2027-01-04T06:00");
        assertWindow(date(2027, 1, 4, 5, 59), date(2026, 12, 16, 4, 0), date(2027, 1, 4, 6, 0));
        GAME_OPTIONS.tower.rotate = true;
        assertWindow(date(2027, 1, 4, 5, 59), date(2027, 1, 4, 4, 0), date(2027, 1, 4, 6, 0));
        assertWindow(date(2027, 1, 4, 6, 0), date(2027, 1, 4, 6, 0), date(2027, 1, 18, 6, 0));
    }

    @Test
    void invalidResetOptionsKeepNativeCadence() {
        var now = date(2027, 1, 4, 10, 0);
        var start = date(2026, 12, 16, 4, 0);
        var end = date(2027, 1, 16, 4, 0);
        configureReset("days", 1, "");
        assertWindow(now, start, end);
        configureReset("weeks", 0, "");
        assertWindow(now, start, end);
        configureReset("hours", -1, "");
        assertWindow(now, start, end);
        configureReset("months", 1, "not a date");
        assertWindow(now, start, end);
        configureReset("months", Integer.MAX_VALUE, "");
        assertWindow(now, start, end);
        configureReset("hours", 1, "2027-01-01T00:00:00.1");
        assertWindow(now, start, end);
        configureReset("hours", 1, "2050-01-01T00:00");
        assertWindow(now, start, end);
        configureReset("months", Integer.MAX_VALUE, "2027-01-10T04:00");
        assertWindow(now, start, end);
        GAME_OPTIONS.tower.rotate = true;
        assertWindow(now, date(2027, 1, 4, 4, 0), date(2027, 1, 5, 4, 0));
    }

    @Test
    void aWeeklyResetSpanningTheSpringClockChangeKeepsItsLocalHour() {
        GAME_OPTIONS.serverTimeZone = "America/Denver";
        configureReset("weeks", 1, "2027-03-07T02:00");
        // March 14 has no local 02:00; it advances to 03:00 on that date only.
        assertWindow(date(2027, 3, 14, 1, 59), date(2027, 3, 7, 2, 0), date(2027, 3, 14, 3, 0));
        assertWindow(date(2027, 3, 14, 3, 0), date(2027, 3, 14, 3, 0), date(2027, 3, 21, 2, 0));
    }

    @Test
    void hourlyResetDoesNotShortenInTheSpringClockChange() {
        GAME_OPTIONS.serverTimeZone = "America/Denver";
        configureReset("hours", 24, "2027-03-13T04:00");
        assertWindow(date(2027, 3, 14, 4, 59), date(2027, 3, 13, 4, 0), date(2027, 3, 14, 5, 0));
        assertWindow(date(2027, 3, 14, 5, 0), date(2027, 3, 14, 5, 0), date(2027, 3, 15, 5, 0));
    }

    @Test
    void aRepeatedLocalHourResetsOnlyOnceAtTheEarlierOffset() {
        GAME_OPTIONS.serverTimeZone = "America/Denver";
        configureReset("weeks", 1, "2027-10-31T01:00");
        var start = Date.from(Instant.parse("2027-11-07T07:00:00Z"));
        assertWindow(
                Date.from(Instant.parse("2027-11-07T06:59:59Z")),
                date(2027, 10, 31, 1, 0),
                start);
        assertWindow(start, start, date(2027, 11, 14, 1, 0));
        assertWindow(
                Date.from(Instant.parse("2027-11-07T08:30:00Z")),
                start,
                date(2027, 11, 14, 1, 0));
    }

    private void configureReset(String unit, int interval, String start) {
        GAME_OPTIONS.tower.resetUnit = unit;
        GAME_OPTIONS.tower.resetInterval = interval;
        GAME_OPTIONS.tower.resetStart = start;
    }

    private void configureWindow(Date start, Date end) {
        config.setScheduleStartTime(start);
        config.setNextScheduleChangeTime(end);
    }

    private void assertWindow(Date now, Date start, Date end) {
        var window = tower.getScheduleWindow(now);
        assertEquals(start, window.startTime());
        assertEquals(end, window.endTime());
        assertFalse(window.startTime().after(now));
        assertTrue(window.endTime().after(now));
    }

    private static Date date(int year, int month, int day, int hour, int minute) {
        return Date.from(
                LocalDateTime.of(year, month, day, hour, minute)
                        .atZone(ServerClock.zone())
                        .toInstant());
    }
}
