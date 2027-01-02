package emu.grasscutter.game.tower;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.*;
import emu.grasscutter.data.excels.tower.TowerScheduleData;
import emu.grasscutter.server.game.*;
import emu.grasscutter.utils.FileUtils;
import emu.grasscutter.utils.ServerClock;
import java.io.IOException;
import java.nio.file.Files;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Serves one Spiral Abyss rotation at a time.
 *
 * <p>When rotation is enabled, the default cadence advances one schedule per day (at
 * {@link #ROTATION_HOUR}) and loops
 * through every schedule in the excel. A schedule names twelve floors, each floor three chambers,
 * each chamber a dungeon, and each dungeon a scene; if that scene has no group scripts the chamber
 * opens onto an empty room. {@link #getPlayableSchedules()} still reports which ones can actually
 * be fought, for boot logs and for the non-rotating "newest playable" fallback.
 */
public class TowerSystem extends BaseGameSystem {
    /** Schedule ids already reported as missing, so each is named once rather than per lookup. */
    private static final java.util.Set<Integer> MISSING_SCHEDULES_REPORTED =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Invalid reset options already reported, to avoid logging on every request. */
    private static final Set<String> INVALID_RESET_OPTIONS_REPORTED =
            java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Daily rotation rolls over at this hour (server local time). */
    private static final int ROTATION_HOUR = 4;

    private TowerScheduleConfig towerScheduleConfig;

    /**
     * Rotations whose every chamber resolves to a scripted scene, ascending. Resolved on first use,
     * never in the constructor: the game server is built before {@code ResourceLoader.loadAll()}
     * runs, so the excel maps are still empty at that point.
     */
    private List<Integer> playableSchedules;

    /** Answers per scene, since one rotation asks about the same scenes repeatedly. */
    private final Map<Integer, Boolean> scriptedScenes = new HashMap<>();

    public TowerSystem(GameServer server) {
        super(server);
        this.load();
    }

    public synchronized void load() {
        try {
            towerScheduleConfig =
                    DataLoader.loadClass("TowerSchedule.json", TowerScheduleConfig.class);
        } catch (Exception e) {
            Grasscutter.getLogger().error("Unable to load tower schedule config.", e);
        }
    }

    public TowerScheduleConfig getTowerScheduleConfig() {
        return towerScheduleConfig;
    }

    // region Rotation

    /** Whether the scene behind a chamber holds anything to fight. */
    private boolean isScripted(int sceneId) {
        return scriptedScenes.computeIfAbsent(
                sceneId,
                id -> {
                    var dir = FileUtils.getScriptPath("Scene/" + id);
                    if (!Files.isDirectory(dir)) return false;
                    try (var stream = Files.newDirectoryStream(dir, "scene" + id + "_group*.lua")) {
                        return stream.iterator().hasNext();
                    } catch (IOException e) {
                        return false;
                    }
                });
    }

    /** Every floor a rotation can put a player on, corridor and schedule floors alike. */
    private static List<Integer> floorsOf(TowerScheduleData schedule) {
        var floors = new ArrayList<Integer>();
        if (schedule.getEntranceFloorId() != null) floors.addAll(schedule.getEntranceFloorId());
        if (schedule.getSchedules() != null) {
            schedule.getSchedules().stream()
                    .filter(Objects::nonNull)
                    .map(TowerScheduleData.ScheduleDetail::getFloorList)
                    .filter(Objects::nonNull)
                    .forEach(floors::addAll);
        }
        return floors;
    }

    /** True when every chamber of every floor leads somewhere with monsters in it. */
    private boolean isPlayable(TowerScheduleData schedule) {
        if (schedule.getSchedules() == null || schedule.getSchedules().isEmpty()) return false;
        var floors = floorsOf(schedule);
        if (floors.isEmpty()) return false;

        for (int floorId : floors) {
            var floorData = GameData.getTowerFloorDataMap().get(floorId);
            if (floorData == null) return false;

            var levels =
                    GameData.getTowerLevelDataMap().values().stream()
                            .filter(level -> level.getLevelGroupId() == floorData.getLevelGroupId())
                            .toList();
            if (levels.isEmpty()) return false;

            for (var level : levels) {
                var dungeon = GameData.getDungeonDataMap().get(level.getDungeonId());
                if (dungeon == null || !isScripted(dungeon.getSceneId())) return false;
            }
        }
        return true;
    }

    /** Playable rotations, ascending. Worked out once, after the resources are in. */
    public synchronized List<Integer> getPlayableSchedules() {
        if (playableSchedules != null) return playableSchedules;

        var all = GameData.getTowerScheduleDataMap();
        if (all.isEmpty()) return List.of(); // Resources are not in yet; do not cache that.

        var playable =
                all.values().stream()
                        .filter(this::isPlayable)
                        .map(TowerScheduleData::getScheduleId)
                        .sorted()
                        .toList();

        if (playable.isEmpty()) {
            Grasscutter.getLogger()
                    .error(
                            "No Spiral Abyss rotation is playable: every one names dungeon scenes this server has no group scripts for.");
        } else {
            Grasscutter.getLogger()
                    .info(
                            "Spiral Abyss: {} of {} rotations are playable, newest is {}.",
                            playable.size(),
                            all.size(),
                            playable.get(playable.size() - 1));
        }

        playableSchedules = playable;
        return playableSchedules;
    }

    /**
     * The rotations actually cycled through: only playable ones, so rotating never opens a floor
     * whose scenes have no scripts. {@code rotationPool <= 0} uses every playable rotation; a
     * positive pool keeps only the newest N of those.
     */
    private List<Integer> getRotationPool() {
        var playable = getPlayableSchedules();
        int pool = GAME_OPTIONS.tower.rotationPool;
        if (pool <= 0 || pool >= playable.size()) return playable;
        return playable.subList(playable.size() - pool, playable.size());
    }

    /** The newest rotation this server can actually build, or 0 if none can be. */
    private int getNewestPlayable() {
        var playable = getPlayableSchedules();
        return playable.isEmpty() ? 0 : playable.get(playable.size() - 1);
    }

    /** Start of the daily rotation period holding {@code now}, at {@link #ROTATION_HOUR}. */
    private static Calendar periodStart(Date now) {
        var calendar = ServerClock.calendar();
        calendar.setTime(now);

        // Hours before the rollover still belong to yesterday's rotation.
        if (calendar.get(Calendar.HOUR_OF_DAY) < ROTATION_HOUR) {
            calendar.add(Calendar.DAY_OF_MONTH, -1);
        }

        calendar.set(Calendar.HOUR_OF_DAY, ROTATION_HOUR);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar;
    }

    private static Calendar periodEnd(Calendar start) {
        var calendar = (Calendar) start.clone();
        calendar.add(Calendar.DAY_OF_MONTH, 1);
        return calendar;
    }

    /** Days since a fixed epoch, so consecutive days pick consecutive rotations. */
    private static long periodOrdinal(Calendar start) {
        return start.get(Calendar.YEAR) * 366L + start.get(Calendar.DAY_OF_YEAR);
    }

    /** Whether the rotation moves on its own, rather than staying on the newest playable one. */
    private static boolean isRotating() {
        return GAME_OPTIONS.tower.scheduleId <= 0 && GAME_OPTIONS.tower.rotate;
    }

    public record ScheduleWindow(Date startTime, Date endTime) {}

    public ScheduleWindow getScheduleWindow() {
        return getScheduleWindow(new Date());
    }

    ScheduleWindow getScheduleWindow(Date now) {
        var period = configuredPeriod(now);
        return period == null ? nativeScheduleWindow(now) : period.window();
    }

    private ScheduleWindow nativeScheduleWindow(Date now) {
        if (!isRotating() && towerScheduleConfig != null) {
            var start = towerScheduleConfig.getScheduleStartTime();
            var end = towerScheduleConfig.getNextScheduleChangeTime();
            if (start != null
                    && end != null
                    && start.before(end)
                    && end.after(now)
                    && end.getTime() - start.getTime() <= MAX_CONFIGURED_WINDOW_MS) {
                return new ScheduleWindow(start, end);
            }
        }
        if (!isRotating() || GAME_OPTIONS.tower.scheduleId > 0) {
            // The live game resets the Spiral Abyss once a month, on the 16th. A configured window
            // of years (the shipped 2022-2030 one) never resets and the client counts down nothing.
            var start = monthStart(now);
            return new ScheduleWindow(start.getTime(), monthEnd(start).getTime());
        }

        var start = periodStart(now);
        return new ScheduleWindow(start.getTime(), periodEnd(start).getTime());
    }

    private record ResetPeriod(ScheduleWindow window, long ordinal) {}

    private static ResetPeriod invalidReset(String reason) {
        if (INVALID_RESET_OPTIONS_REPORTED.add(reason)) {
            Grasscutter.getLogger()
                    .warn("Invalid tower reset configuration ({}); using native cadence.", reason);
        }
        return null;
    }

    /**
     * A single period drives both the reset window and the optional layout rotation. Weeks and
     * months follow the local calendar; hours are elapsed time from the anchor instant.
     */
    private ResetPeriod configuredPeriod(Date now) {
        var options = GAME_OPTIONS.tower;
        var unit =
                options.resetUnit == null ? "" : options.resetUnit.trim().toLowerCase(Locale.ROOT);
        if (unit.isEmpty()) return null;
        int interval = options.resetInterval;
        if (interval <= 0) return invalidReset("resetInterval must be positive");

        var defaultAnchor =
                switch (unit) {
                    case "months" -> LocalDateTime.of(1970, 1, MONTHLY_RESET_DAY, ROTATION_HOUR, 0);
                    case "weeks" -> LocalDateTime.of(1970, 1, 5, ROTATION_HOUR, 0);
                    case "hours" -> LocalDateTime.of(1970, 1, 1, ROTATION_HOUR, 0);
                    default -> null;
                };
        if (defaultAnchor == null) return invalidReset("unknown resetUnit");

        try {
            var anchor =
                    options.resetStart == null || options.resetStart.isBlank()
                            ? defaultAnchor
                            : LocalDateTime.parse(options.resetStart.trim());
            if (anchor.getNano() != 0) return invalidReset("resetStart must use whole seconds");
            var zone = ServerClock.zone();
            var anchorInstant = anchor.atZone(zone).toInstant();
            var instant = now.toInstant();
            // A future start activates the custom cadence at that boundary, not on restart.
            if (anchorInstant.isAfter(instant)) {
                if (!supportedWindow(
                        anchorInstant, resetBoundary(anchor, unit, interval, 1, zone))) {
                    return invalidReset("reset window outside supported timestamp range");
                }
                var nativeWindow = nativeScheduleWindow(now);
                var activation = Date.from(anchorInstant);
                if (nativeWindow.startTime().before(activation)
                        && nativeWindow.endTime().after(activation)) {
                    nativeWindow = new ScheduleWindow(nativeWindow.startTime(), activation);
                }
                return new ResetPeriod(nativeWindow, periodOrdinal(periodStart(now)));
            }

            var localNow = instant.atZone(zone).toLocalDateTime();
            long ordinal =
                    switch (unit) {
                        case "months" ->
                                Math.floorDiv(
                                        ChronoUnit.MONTHS.between(
                                                YearMonth.from(anchor), YearMonth.from(localNow)),
                                        interval);
                        case "weeks" ->
                                Math.floorDiv(
                                        ChronoUnit.DAYS.between(
                                                anchor.toLocalDate(), localNow.toLocalDate()),
                                        7L * interval);
                        default ->
                                Math.floorDiv(
                                        Duration.between(anchorInstant, instant).getSeconds(),
                                        3600L * interval);
                    };

            var start = resetBoundary(anchor, unit, interval, ordinal, zone);
            if (start.isAfter(instant)) {
                start = resetBoundary(anchor, unit, interval, --ordinal, zone);
            }
            var end = resetBoundary(anchor, unit, interval, ordinal + 1, zone);
            if (!supportedWindow(start, end)) {
                return invalidReset("reset window outside supported timestamp range");
            }
            return new ResetPeriod(new ScheduleWindow(Date.from(start), Date.from(end)), ordinal);
        } catch (DateTimeException | ArithmeticException e) {
            return invalidReset("malformed resetStart or out-of-range reset interval");
        }
    }

    /** Schedule timestamps are passed to the client as 32-bit epoch seconds. */
    private static boolean supportedWindow(Instant start, Instant end) {
        return start.isBefore(end)
                && start.getEpochSecond() >= 0
                && end.getEpochSecond() <= Integer.MAX_VALUE;
    }

    /** Calculate each boundary from the original anchor, never from a clamped or shifted date. */
    private static Instant resetBoundary(
            LocalDateTime anchor, String unit, int interval, long ordinal, ZoneId zone) {
        long offset = Math.multiplyExact(ordinal, (long) interval);
        return switch (unit) {
            case "months" -> anchor.plusMonths(offset).atZone(zone).toInstant();
            case "weeks" -> anchor.plusWeeks(offset).atZone(zone).toInstant();
            default -> anchor.atZone(zone).toInstant().plusSeconds(Math.multiplyExact(offset, 3600L));
        };
    }

    /** Longest TowerSchedule.json window still taken as one period (a bit over a month). */
    static final long MAX_CONFIGURED_WINDOW_MS = 45L * 24 * 60 * 60 * 1000;

    /** Day of the month the monthly period starts on, at {@link #ROTATION_HOUR}. */
    static final int MONTHLY_RESET_DAY = 16;

    /** Start of the monthly period holding {@code now}: the last 16th at 04:00. */
    private static Calendar monthStart(Date now) {
        var calendar = ServerClock.calendar();
        calendar.setTime(now);
        var start = (Calendar) calendar.clone();
        start.set(Calendar.DAY_OF_MONTH, MONTHLY_RESET_DAY);
        start.set(Calendar.HOUR_OF_DAY, ROTATION_HOUR);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);
        if (start.after(calendar)) start.add(Calendar.MONTH, -1);
        return start;
    }

    private static Calendar monthEnd(Calendar start) {
        var calendar = (Calendar) start.clone();
        calendar.add(Calendar.MONTH, 1);
        return calendar;
    }

    /** When the rotation on offer began. */
    public Date getScheduleStartTime() {
        return getScheduleWindow().startTime();
    }

    /** When it gives way to the next one. The client counts down to this. */
    public Date getNextScheduleChangeTime() {
        return getScheduleWindow().endTime();
    }

    // endregion

    public TowerScheduleData getCurrentTowerScheduleData() {
        return getCurrentTowerScheduleData(new Date());
    }

    TowerScheduleData getCurrentTowerScheduleData(Date now) {
        // A pinned id is served as asked, playable or not - that is what pinning is for.
        int pinned = GAME_OPTIONS.tower.scheduleId;
        if (pinned > 0) {
            var data = GameData.getTowerScheduleDataMap().get(pinned);
            if (data != null) return data;
            Grasscutter.getLogger()
                    .error("Spiral Abyss rotation {} does not exist; rotating instead.", pinned);
        }

        if (isRotating()) {
            var pool = getRotationPool();
            if (!pool.isEmpty()) {
                var period = configuredPeriod(now);
                long ordinal = period == null ? periodOrdinal(periodStart(now)) : period.ordinal();
                int index = Math.floorMod(ordinal, pool.size());
                var data = GameData.getTowerScheduleDataMap().get(pool.get(index).intValue());
                if (data != null) return data;
            }
        } else {
            // The newest rotation the resources can build is as close to the live game as this
            // server gets; anything older is a step backwards from it.
            var newest = getNewestPlayable();
            if (newest > 0) {
                var data = GameData.getTowerScheduleDataMap().get(newest);
                if (data != null) return data;
            }
        }

        // Nothing validated - fall back to whatever the config file names, so a resource set this
        // check does not understand still opens the abyss rather than closing it entirely.
        var fallback = GameData.getTowerScheduleDataMap().get(towerScheduleConfig.getScheduleId());
        if (fallback == null) {
            // The resource pack does not change while the server runs, so this is the same
            // complaint every time anyone opens the abyss - twelve lines in a ten-minute log.
            var logger = Grasscutter.getLogger();
            var firstTime = MISSING_SCHEDULES_REPORTED.add(towerScheduleConfig.getScheduleId());
            (firstTime ? logger.atError() : logger.atDebug())
                    .log(
                            "Could not get current tower schedule data by schedule id {}, please check your resource files",
                            towerScheduleConfig.getScheduleId());
        }
        return fallback;
    }

    public List<Integer> getAllFloors() {
        var schedule = this.getCurrentTowerScheduleData();
        if (schedule == null) return List.of();

        List<Integer> floors = new ArrayList<>(schedule.getEntranceFloorId());
        floors.addAll(this.getScheduleFloors());
        return floors;
    }

    public List<Integer> getScheduleFloors() {
        var schedule = this.getCurrentTowerScheduleData();
        // TowerScheduleData.onLoad drops the empty slots, so the first one left is the live half.
        if (schedule == null || schedule.getSchedules().isEmpty()) return List.of();
        return schedule.getSchedules().get(0).getFloorList();
    }

    public int getNextFloorId(int floorId) {
        var schedule = this.getCurrentTowerScheduleData();
        if (schedule == null) return 0;

        var entranceFloors = schedule.getEntranceFloorId();
        var scheduleFloors = getScheduleFloors();
        var nextId = 0;

        // find in entrance floors first
        for (int i = 0; i < entranceFloors.size() - 1; i++) {
            if (floorId == entranceFloors.get(i)) {
                nextId = entranceFloors.get(i + 1);
            }
        }

        if (!entranceFloors.isEmpty()
                && floorId == entranceFloors.get(entranceFloors.size() - 1)
                && !scheduleFloors.isEmpty()) {
            nextId = scheduleFloors.get(0);
        }

        if (nextId != 0) {
            return nextId;
        }

        // find in schedule floors
        for (int i = 0; i < scheduleFloors.size() - 1; i++) {
            if (floorId == scheduleFloors.get(i)) {
                nextId = scheduleFloors.get(i + 1);
            }
        }
        return nextId;
    }

    public Integer getLastEntranceFloor() {
        var schedule = this.getCurrentTowerScheduleData();
        if (schedule == null || schedule.getEntranceFloorId().isEmpty()) return 0;
        return schedule.getEntranceFloorId().get(schedule.getEntranceFloorId().size() - 1);
    }
}
