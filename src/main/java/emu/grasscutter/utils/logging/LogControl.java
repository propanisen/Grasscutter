package emu.grasscutter.utils.logging;

import static emu.grasscutter.config.Configuration.GAME_INFO;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.turbo.TurboFilter;
import ch.qos.logback.core.spi.FilterReply;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.Grasscutter.ServerDebugMode;
import emu.grasscutter.config.ConfigContainer;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import org.slf4j.LoggerFactory;
import org.slf4j.Marker;

/**
 * Switches the server log at runtime: normal or development mode, plus single areas.
 *
 * <p>Info, warnings and errors are always written; only development (debug) messages are switched.
 * Nearly all code shares one logger, so an area is recognised by the class that writes the message.
 * That lookup only happens for debug messages while at least one area is switched.
 */
public final class LogControl {
    private static final String ROOT_LOGGER = "emu.grasscutter";
    private static final StackWalker WALKER = StackWalker.getInstance();

    /** Switched areas: true shows its debug messages, false hides them. Replaced, never changed. */
    private static volatile Map<LogArea, Boolean> areas = Map.of();

    private static boolean installed = false;

    private LogControl() {}

    /** Applies {@code server.logging} from the config at startup. */
    public static void applyConfig(ConfigContainer.Logging options) {
        install();
        if (options == null) return;
        // Normal mode leaves the level alone, so the LOG_LEVEL environment variable still works.
        if ("dev".equalsIgnoreCase(options.mode)) setLevel(Level.DEBUG);
        else if (!"normal".equalsIgnoreCase(options.mode)) {
            Grasscutter.getLogger()
                    .warn("Unknown server.logging.mode '{}', use normal or dev.", options.mode);
        }
        if (options.areas == null) return;
        for (String name : options.areas) {
            var area = LogArea.byName(name);
            if (area == null) {
                Grasscutter.getLogger().warn("Unknown log area '{}' in server.logging.areas.", name);
            } else {
                setArea(area, true);
            }
        }
    }

    /** Short log: no development messages, no packets, no single areas. */
    public static void normal() {
        install();
        areas = Map.of();
        setPackets(false);
        setLevel(Level.INFO);
    }

    /** Development log. Packets stay as they are: they fill the log within minutes. */
    public static void dev() {
        install();
        areas = Map.of();
        setLevel(Level.DEBUG);
    }

    public static boolean isDev() {
        return Grasscutter.getLogger().getEffectiveLevel().levelInt <= Level.DEBUG_INT;
    }

    /** Shows or hides one area's development messages, whatever the mode is. */
    public static synchronized void setArea(LogArea area, boolean on) {
        install();
        if (area == LogArea.PACKETS) {
            setPackets(on);
            return;
        }
        var changed = new EnumMap<LogArea, Boolean>(LogArea.class);
        changed.putAll(areas);
        changed.put(area, on);
        areas = Collections.unmodifiableMap(changed);
    }

    /** Whether an area's development messages are written right now. */
    public static boolean isShown(LogArea area) {
        if (area == LogArea.PACKETS) return GAME_INFO.logPackets != ServerDebugMode.NONE;
        return areas.getOrDefault(area, isDev());
    }

    private static void setPackets(boolean on) {
        GAME_INFO.logPackets = on ? ServerDebugMode.ALL : ServerDebugMode.NONE;
        GAME_INFO.isShowPacketPayload = on;
    }

    private static void setLevel(Level level) {
        // -debug sets the level on the Grasscutter logger itself; let it follow its parent again.
        Grasscutter.getLogger().setLevel(null);
        ((Logger) LoggerFactory.getLogger(ROOT_LOGGER)).setLevel(level);
    }

    private static synchronized void install() {
        if (installed) return;
        var filter = new AreaFilter();
        filter.setName("log-areas");
        filter.start();
        ((LoggerContext) LoggerFactory.getILoggerFactory()).addTurboFilter(filter);
        installed = true;
    }

    /** ACCEPT or DENY for a debug message of this class, NEUTRAL when no switched area covers it. */
    static FilterReply decide(Map<LogArea, Boolean> switched, String className) {
        var reply = FilterReply.NEUTRAL;
        for (var entry : switched.entrySet()) {
            if (!entry.getKey().covers(className)) continue;
            if (entry.getValue()) return FilterReply.ACCEPT; // A class can be in two areas.
            reply = FilterReply.DENY;
        }
        return reply;
    }

    private static final class AreaFilter extends TurboFilter {
        @Override
        public FilterReply decide(
                Marker marker,
                Logger logger,
                Level level,
                String format,
                Object[] params,
                Throwable error) {
            var switched = areas;
            if (switched.isEmpty()
                    || level.levelInt != Level.DEBUG_INT
                    || !logger.getName().startsWith(ROOT_LOGGER)) {
                return FilterReply.NEUTRAL;
            }
            return LogControl.decide(switched, callingClass());
        }

        private static String callingClass() {
            return WALKER.walk(
                    frames ->
                            frames.map(StackWalker.StackFrame::getClassName)
                                    .filter(
                                            name ->
                                                    !name.startsWith("ch.qos.logback.")
                                                            && !name.startsWith("org.slf4j.")
                                                            && !name.equals(
                                                                    AreaFilter.class.getName()))
                                    .findFirst()
                                    .orElse(""));
        }
    }
}
