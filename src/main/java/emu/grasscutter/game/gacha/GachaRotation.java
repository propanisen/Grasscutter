package emu.grasscutter.game.gacha;

import emu.grasscutter.config.ConfigContainer.BannerRotationOptions;
import java.time.Instant;
import java.util.Collection;
import java.util.TreeSet;

/**
 * Plays the event banners of {@code Banners.json} one after another instead of by their dates.
 *
 * <p>Event banners that start at the same {@code beginTime} form one phase, as a character banner
 * and its weapon banner do. The phases keep the order of their {@code beginTime}; their dates only
 * give that order. From {@link BannerRotationOptions#start} on, each phase runs for the configured
 * weeks plus hours (one week by default), the same for every player. After the last phase the rotation
 * starts over, or stays on the last phase when {@link BannerRotationOptions#loop} is off.
 */
final class GachaRotation {
    private static final long WEEK = 7L * 24 * 3600;

    /** Phase begin times of the loaded banners, ascending. */
    private static volatile long[] phases = {};

    private GachaRotation() {}

    /** Whether the rotation decides when this banner is shown. */
    static boolean rotates(GachaBanner banner, BannerRotationOptions options) {
        if (options == null || !options.enabled || banner.getBeginTime() <= 0) return false;
        return switch (banner.getBannerType()) {
            case EVENT, CHARACTER, CHARACTER2, WEAPON -> true;
            default -> false;
        };
    }

    /** Remember the phases of the loaded banners. */
    static void load(Collection<GachaBanner> banners) {
        var begins = new TreeSet<Long>();
        for (var banner : banners) {
            if (banner.isDisabled() || banner.getBeginTime() <= 0) continue;
            switch (banner.getBannerType()) {
                case EVENT, CHARACTER, CHARACTER2, WEAPON ->
                        begins.add((long) banner.getBeginTime());
                default -> {}
            }
        }
        phases = begins.stream().mapToLong(Long::longValue).toArray();
    }

    /**
     * Give an empty {@code start} the current day, 04:00 UTC, so a new server begins with the first
     * banner. Returns whether it changed and should be saved.
     */
    static boolean fixStart(BannerRotationOptions options, long now) {
        if (options == null || !options.enabled) return false;
        if (options.start != null && !options.start.isBlank()) return false;
        long day = 24L * 3600;
        long begin = Math.floorDiv(now - 4 * 3600, day) * day + 4 * 3600;
        options.start = Instant.ofEpochSecond(begin).toString();
        return true;
    }

    static int phaseCount() {
        return phases.length;
    }

    /** Whether this rotating banner belongs to the phase running at {@code now}. */
    static boolean isActive(GachaBanner banner, BannerRotationOptions options, long now) {
        int phase = phaseAt(options, now);
        return phase >= 0 && phases[phase] == banner.getBeginTime();
    }

    /** The phase running at {@code now}, or -1 without banners. */
    static int phaseAt(BannerRotationOptions options, long now) {
        int count = phases.length;
        if (count == 0) return -1;
        long slot = Math.max(0, Math.floorDiv(now - start(options), period(options)));
        if (options.loop) return (int) (slot % count);
        return (int) Math.min(slot, count - 1);
    }

    /** Begin and end of the running phase, as the wish screen shows them. */
    static int[] window(BannerRotationOptions options, long now) {
        long start = start(options);
        long period = period(options);
        long slot = Math.max(0, Math.floorDiv(now - start, period));
        // Before the start the first phase runs already, from now on.
        long begin = Math.min(start + slot * period, now);
        long end = start + (slot + 1) * period - 1;
        // Staying on the last phase: it no longer ends.
        if (!options.loop && slot >= phases.length - 1) end = Integer.MAX_VALUE;
        return new int[] {
            (int) Math.min(begin, Integer.MAX_VALUE), (int) Math.min(end, Integer.MAX_VALUE)
        };
    }

    private static long start(BannerRotationOptions options) {
        try {
            return Instant.parse(options.start).getEpochSecond();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static long period(BannerRotationOptions options) {
        long duration =
                Math.max(0, options.weeks) * WEEK + Math.max(0, options.hours) * 3600L;
        return duration > 0 ? duration : WEEK;
    }
}
