package emu.grasscutter.utils;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;

import emu.grasscutter.Grasscutter;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Calendar;
import java.util.TimeZone;

/** The time zone of the server's day, {@code gameOptions.serverTimeZone}. */
public final class ServerClock {
    private static final ZoneId FALLBACK = ZoneId.of("Asia/Shanghai");

    private record Parsed(String name, ZoneId zone) {}

    private static volatile Parsed parsed = new Parsed("", FALLBACK);

    private ServerClock() {}

    /** Every daily, weekly and monthly change happens at 4:00 in this zone. */
    public static ZoneId zone() {
        var name = GAME_OPTIONS.serverTimeZone == null ? "" : GAME_OPTIONS.serverTimeZone.trim();
        var last = parsed;
        if (!last.name().equals(name)) {
            last = new Parsed(name, parse(name));
            parsed = last;
        }
        return last.zone();
    }

    static ZoneId parse(String name) {
        if (name.isEmpty()) return FALLBACK;
        try {
            return ZoneId.of(name);
        } catch (DateTimeException e) {
            Grasscutter.getLogger()
                    .warn(
                            "serverTimeZone \"{}\" is no time zone (try \"UTC+1\" or \"Europe/Berlin\"),"
                                    + " using {}.",
                            name,
                            FALLBACK);
            return FALLBACK;
        }
    }

    /** The current time as a calendar in the server's zone. */
    public static Calendar calendar() {
        return Calendar.getInstance(TimeZone.getTimeZone(zone()));
    }
}
