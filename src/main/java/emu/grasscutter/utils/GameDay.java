package emu.grasscutter.utils;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/** Days and weeks that start at 04:00 in the server's time zone. */
public final class GameDay {
    private static final int RESET_HOUR = 4;

    private GameDay() {}

    public static LocalDate date(long epochSeconds) {
        return Instant.ofEpochSecond(epochSeconds)
                .atZone(ServerClock.zone())
                .minusHours(RESET_HOUR)
                .toLocalDate();
    }

    /** When the day holding this time began, in epoch seconds. */
    public static long startOfDay(long epochSeconds) {
        return resetTime(date(epochSeconds));
    }

    public static int dateKey(long epochSeconds) {
        var date = date(epochSeconds);
        return date.getYear() * 10000 + date.getMonthValue() * 100 + date.getDayOfMonth();
    }

    public static boolean crossedWeeklyReset(long lastReset, long currentTime) {
        return startOfWeek(currentTime).isAfter(startOfWeek(lastReset));
    }

    public static long weeklyResetTime(long epochSeconds) {
        return resetTime(startOfWeek(epochSeconds));
    }

    public static long nextWeeklyResetTime(long epochSeconds) {
        return resetTime(startOfWeek(epochSeconds).plusWeeks(1));
    }

    private static LocalDate startOfWeek(long epochSeconds) {
        return date(epochSeconds).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static long resetTime(LocalDate date) {
        return date.atTime(RESET_HOUR, 0).atZone(ServerClock.zone()).toEpochSecond();
    }
}
