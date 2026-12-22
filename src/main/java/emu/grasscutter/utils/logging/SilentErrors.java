package emu.grasscutter.utils.logging;

import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Counts errors the code deliberately survives ({@code catch (Throwable ignored)}).
 *
 * <p>The catch blocks keep their behaviour; they only report here. Each place writes one short line
 * the first time it is hit, and stack traces for its first few errors in development mode, so a
 * place that fails on every hit in combat cannot flood the log. {@code log hidden} lists them all.
 */
public final class SilentErrors {
    /** Stack traces written per place in development mode. */
    static final int MAX_TRACES = 5;

    // Its own logger: some callers run before the Grasscutter class is initialized.
    private static final Logger logger = LoggerFactory.getLogger(SilentErrors.class);
    private static final StackWalker WALKER = StackWalker.getInstance();
    private static final ConcurrentMap<String, Entry> PLACES = new ConcurrentHashMap<>();

    private SilentErrors() {}

    /** One place in the code, how often it swallowed an error, and the latest error. */
    public record Place(String where, int count, String lastError) {}

    private static final class Entry {
        final AtomicInteger count = new AtomicInteger();
        final AtomicInteger traces = new AtomicInteger();
        volatile String lastError = "";
    }

    /** Call this first in the catch block; the calling line names the place. Never throws. */
    public static void note(Throwable error) {
        try {
            String where =
                    WALKER.walk(frames -> frames.skip(1).findFirst())
                            .map(f -> simpleName(f.getClassName()) + ":" + f.getLineNumber())
                            .orElse("unknown");
            var entry = PLACES.computeIfAbsent(where, key -> new Entry());
            entry.lastError = describe(error);
            if (entry.count.incrementAndGet() == 1) {
                logger.warn("Skipped an error at {}: {}", where, entry.lastError);
            }
            if (logger.isDebugEnabled() && entry.traces.incrementAndGet() <= MAX_TRACES) {
                logger.debug("Details of the skipped error at {}", where, error);
            }
        } catch (Throwable reportingFailed) {
            // Reporting must never break code that was written to carry on.
        }
    }

    /** All places hit since the start or the last {@link #clear()}, most frequent first. */
    public static List<Place> places() {
        return PLACES.entrySet().stream()
                .map(e -> new Place(e.getKey(), e.getValue().count.get(), e.getValue().lastError))
                .sorted(
                        Comparator.comparingInt(Place::count)
                                .reversed()
                                .thenComparing(Place::where))
                .toList();
    }

    public static void clear() {
        PLACES.clear();
    }

    private static String describe(Throwable error) {
        if (error == null) return "unknown error";
        String message = error.getMessage();
        String name = error.getClass().getSimpleName();
        if (message == null || message.isBlank()) return name;
        message = message.replaceAll("\\s+", " ");
        return name + ": " + (message.length() > 200 ? message.substring(0, 200) + "..." : message);
    }

    private static String simpleName(String className) {
        String name = className.substring(className.lastIndexOf('.') + 1);
        int nested = name.indexOf('$');
        return nested > 0 ? name.substring(0, nested) : name;
    }
}
