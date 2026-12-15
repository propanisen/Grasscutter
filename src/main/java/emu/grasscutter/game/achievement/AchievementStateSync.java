package emu.grasscutter.game.achievement;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.achievement.AchievementData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.WatcherTriggerType;
import emu.grasscutter.game.quest.enums.ParentQuestState;
import emu.grasscutter.game.quest.enums.QuestState;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Server-side achievements: finished quests, revealed map areas, unlocked waypoints, Statue of The
 * Seven levels and opened world chests. The client never reports these, so the server has to grant
 * them.
 *
 * <p>Quest, area and waypoint achievements are read from the player's state, so they also catch up
 * on progress made before this existed. Chest achievements count each opening.
 */
public final class AchievementStateSync {
    /** Waypoints counted by TRIGGER_UNLOCK_TRANS_POINT; Domains and other points do not count. */
    static final String TRANS_POINT_TYPE = "SceneTransPoint";

    private AchievementStateSync() {}

    /** What a state achievement needs to know about the player. */
    interface State {
        boolean questFinished(int subQuestId);

        boolean parentQuestFinished(int mainQuestId);

        boolean areaUnlocked(int level1AreaId);

        int unlockedTransPoints(Set<Integer> level1AreaIds);

        /** Level of the Statue of The Seven of a city; 0 when never offered to. */
        int cityLevel(int cityId);
    }

    /** Raise every state achievement to what the player's state says, with update packets. */
    public static void sync(Player player) {
        apply(player, true);
    }

    /** Same as {@link #sync}, without packets: for the login, before the full list is sent. */
    static void syncQuietly(Player player) {
        apply(player, false);
    }

    private static void apply(Player player, boolean notify) {
        try {
            var achievements = player == null ? null : player.getAchievements();
            if (achievements == null) return;
            var targets = targets(achievements, new PlayerState(player));
            if (targets.isEmpty()) return;
            if (notify) {
                achievements.progressBatch(targets);
                AchievementWatchers.sendWatcherChanges(player, achievements, targets.keySet());
            } else {
                achievements.progressBatchQuietly(targets);
            }
        } catch (Throwable t) {
            Grasscutter.getLogger()
                    .warn(
                            "[Achievement] state sync failed uid={}: {}",
                            player == null ? 0 : player.getUid(),
                            t.toString());
        }
    }

    /** New progress for every unfinished state achievement the player has advanced. */
    static Map<Integer, Integer> targets(Achievements achievements, State state) {
        var targets = new LinkedHashMap<Integer, Integer>();
        for (AchievementData data : GameData.getAchievementDataMap().values()) {
            if (data == null || !data.isUsed() || data.getTriggerConfig() == null) continue;
            int progress = progress(data, state);
            if (progress <= 0 || achievements.isFinished(data.getId())) continue;
            var current = achievements.getAchievement(data.getId());
            if (current == null) continue;
            int next = Math.min(Math.max(1, data.getProgress()), progress);
            if (next > current.getCurProgress()) targets.put(data.getId(), next);
        }
        return targets;
    }

    /** Progress the player's state gives this achievement; 0 for other triggers. */
    static int progress(AchievementData data, State state) {
        var config = data.getTriggerConfig();
        var type = config.getTriggerType();
        if (type == null) return 0;
        String[] params = config.getParamList();
        int total = Math.max(1, data.getProgress());
        return switch (type) {
            case TRIGGER_FINISH_QUEST_AND -> all(ids(params, 0), state::questFinished) ? total : 0;
            case TRIGGER_FINISH_QUEST_OR -> count(ids(params, 0), state::questFinished);
            case TRIGGER_FINISH_PARENT_QUEST_AND ->
                    all(ids(params, 0), state::parentQuestFinished) ? total : 0;
            case TRIGGER_FINISH_PARENT_QUEST_OR ->
                    count(ids(params, 0), state::parentQuestFinished);
            case TRIGGER_UNLOCK_AREA -> all(ids(params, 0), state::areaUnlocked) ? total : 0;
            case TRIGGER_UNLOCK_TRANS_POINT -> {
                var areas = ids(params, 2);
                yield areas.isEmpty() ? 0 : state.unlockedTransPoints(areas);
            }
            case TRIGGER_CITY_LEVEL_UP -> {
                // Statue of The Seven at a level: the oculus achievements of each region.
                var cities = ids(params, 0);
                var levels = ids(params, 1);
                if (cities.size() != 1 || levels.size() != 1) yield 0;
                yield state.cityLevel(cities.iterator().next()) >= levels.iterator().next()
                        ? total
                        : 0;
            }
            default -> 0;
        };
    }

    /** A world chest was opened in {@code level1AreaId}: count it for that region's stages. */
    public static void onChestOpened(Player player, int gadgetId, int level1AreaId) {
        try {
            var achievements = player == null ? null : player.getAchievements();
            if (achievements == null || level1AreaId <= 0) return;
            var targets = chestTargets(achievements, gadgetId, level1AreaId);
            if (targets.isEmpty()) return;
            achievements.progressBatch(targets);
            AchievementWatchers.sendWatcherChanges(player, achievements, targets.keySet());
        } catch (Throwable t) {
            Grasscutter.getLogger()
                    .warn(
                            "[Achievement] chest count failed uid={}: {}",
                            player == null ? 0 : player.getUid(),
                            t.toString());
        }
    }

    static Map<Integer, Integer> chestTargets(
            Achievements achievements, int gadgetId, int level1AreaId) {
        return countTargets(
                achievements,
                config ->
                        // Mondstadt and Liyue use the older trigger with the same params:
                        // chests, city, areas.
                        (config.getTriggerType() == WatcherTriggerType.TRIGGER_OPEN_WORLD_CHEST
                                        || config.getTriggerType()
                                                == WatcherTriggerType
                                                        .TRIGGER_OPEN_CHEST_WITH_GADGET_ID)
                                && ids(config.getParamList(), 0).contains(gadgetId)
                                && ids(config.getParamList(), 2).contains(level1AreaId));
    }

    /** A ley line blossom reward was claimed: {@code refreshTypeId} 1 wealth, 3 revelation. */
    public static void onBlossomClaimed(Player player, int refreshTypeId) {
        try {
            var achievements = player == null ? null : player.getAchievements();
            if (achievements == null) return;
            var targets = blossomTargets(achievements, refreshTypeId);
            if (targets.isEmpty()) return;
            achievements.progressBatch(targets);
            AchievementWatchers.sendWatcherChanges(player, achievements, targets.keySet());
        } catch (Throwable t) {
            Grasscutter.getLogger()
                    .warn(
                            "[Achievement] blossom count failed uid={}: {}",
                            player == null ? 0 : player.getUid(),
                            t.toString());
        }
    }

    static Map<Integer, Integer> blossomTargets(Achievements achievements, int refreshTypeId) {
        return countTargets(
                achievements,
                config ->
                        config.getTriggerType() == WatcherTriggerType.TRIGGER_OPEN_BLOSSOM_CHEST
                                && ids(config.getParamList(), 0).contains(refreshTypeId));
    }

    /** One more for every unfinished counting achievement the matcher accepts. */
    private static Map<Integer, Integer> countTargets(
            Achievements achievements,
            java.util.function.Predicate<
                            emu.grasscutter.data.excels.BattlePassMissionData.TriggerConfig>
                    matches) {
        var targets = new LinkedHashMap<Integer, Integer>();
        var counted = new HashSet<Integer>();
        for (AchievementData data : GameData.getAchievementDataMap().values()) {
            if (data == null || !data.isUsed() || data.getTriggerConfig() == null) continue;
            if (!matches.test(data.getTriggerConfig())) continue;
            // Stages share one counter: count once per group, on its lowest stage.
            int group =
                    data.getGroupAchievementIdList().stream()
                            .mapToInt(Integer::intValue)
                            .min()
                            .orElse(data.getId());
            if (!counted.add(group)) continue;
            int id = group;
            var achievement = achievements.getAchievement(id);
            if (achievement == null) continue;
            int current = achievement.getCurProgress();
            int total = achievement.getTotalProgress();
            for (int linkedId : data.getGroupAchievementIdList()) {
                var stage = achievements.getAchievement(linkedId);
                if (stage == null) continue;
                current = Math.max(current, stage.getCurProgress());
                total = Math.max(total, stage.getTotalProgress());
            }
            if (current < total) targets.put(id, current + 1);
        }
        return targets;
    }

    /** Ids of one Excel param, separated by commas or semicolons. */
    static Set<Integer> ids(String[] params, int index) {
        var ids = new HashSet<Integer>();
        if (params == null || index >= params.length || params[index] == null) return ids;
        for (String part : params[index].split("[,;]")) {
            try {
                if (!part.isBlank()) ids.add(Integer.parseInt(part.trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return ids;
    }

    private static boolean all(Set<Integer> ids, java.util.function.IntPredicate test) {
        if (ids.isEmpty()) return false;
        for (int id : ids) if (!test.test(id)) return false;
        return true;
    }

    private static int count(Set<Integer> ids, java.util.function.IntPredicate test) {
        int count = 0;
        for (int id : ids) if (test.test(id)) count++;
        return count;
    }

    private record PlayerState(Player player) implements State {
        @Override
        public boolean questFinished(int subQuestId) {
            var quest = player.getQuestManager().getQuestById(subQuestId);
            return quest != null && quest.getState() == QuestState.QUEST_STATE_FINISHED;
        }

        @Override
        public boolean parentQuestFinished(int mainQuestId) {
            var quest = player.getQuestManager().getMainQuestById(mainQuestId);
            return quest != null
                    && (quest.isFinished()
                            || quest.getState() == ParentQuestState.PARENT_QUEST_STATE_FINISHED);
        }

        @Override
        public boolean areaUnlocked(int level1AreaId) {
            var areas = player.getUnlockedSceneAreas();
            if (areas == null) return false;
            for (var ids : areas.values()) {
                if (ids != null && ids.contains(level1AreaId)) return true;
            }
            return false;
        }

        @Override
        public int unlockedTransPoints(Set<Integer> level1AreaIds) {
            var points = player.getUnlockedScenePoints();
            if (points == null) return 0;
            int count = 0;
            for (var entry : points.entrySet()) {
                if (entry.getValue() == null) continue;
                for (int pointId : entry.getValue()) {
                    var point = GameData.getScenePointEntryById(entry.getKey(), pointId);
                    if (point == null || point.getPointData() == null) continue;
                    var data = point.getPointData();
                    if (TRANS_POINT_TYPE.equals(data.getType())
                            && level1AreaIds.contains(data.getAreaId())) count++;
                }
            }
            return count;
        }

        @Override
        public int cityLevel(int cityId) {
            var cities = player.getCityInfoData();
            var city = cities == null ? null : cities.get(cityId);
            return city == null ? 0 : city.getLevel();
        }
    }
}
