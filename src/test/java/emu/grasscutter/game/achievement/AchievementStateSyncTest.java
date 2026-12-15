package emu.grasscutter.game.achievement;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.achievement.AchievementData;
import emu.grasscutter.game.player.Player;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ServerResourceFixture.class)
class AchievementStateSyncTest {
    /** Sub quests 101 and 102 finished, parent 72105 finished, areas 1-3, 5 waypoints. */
    private static final AchievementStateSync.State STATE =
            new AchievementStateSync.State() {
                @Override
                public boolean questFinished(int subQuestId) {
                    return subQuestId == 101 || subQuestId == 102;
                }

                @Override
                public boolean parentQuestFinished(int mainQuestId) {
                    return mainQuestId == 72105;
                }

                @Override
                public boolean areaUnlocked(int level1AreaId) {
                    return level1AreaId >= 1 && level1AreaId <= 3;
                }

                @Override
                public int unlockedTransPoints(Set<Integer> level1AreaIds) {
                    return level1AreaIds.contains(1) ? 5 : 0;
                }

                @Override
                public int cityLevel(int cityId) {
                    return cityId == 1 ? 10 : 4;
                }
            };

    @Test
    void questAreaAndWaypointAchievementsFollowThePlayersState() {
        assertEquals(1, progress(row(1, 1, "TRIGGER_FINISH_QUEST_AND", "101,102")));
        assertEquals(0, progress(row(1, 1, "TRIGGER_FINISH_QUEST_AND", "101,103")));
        assertEquals(1, progress(row(1, 1, "TRIGGER_FINISH_QUEST_OR", "103,102")));
        assertEquals(0, progress(row(1, 1, "TRIGGER_FINISH_QUEST_OR", "103")));
        assertEquals(1, progress(row(1, 1, "TRIGGER_FINISH_PARENT_QUEST_AND", "72105")));
        assertEquals(0, progress(row(1, 1, "TRIGGER_FINISH_PARENT_QUEST_OR", "72122")));
        assertEquals(1, progress(row(1, 1, "TRIGGER_UNLOCK_AREA", "1;2;3")));
        assertEquals(0, progress(row(1, 1, "TRIGGER_UNLOCK_AREA", "1;2;3;4")));
        assertEquals(5, progress(row(1, 23, "TRIGGER_UNLOCK_TRANS_POINT", "1", "1", "1,2,3,4")));
        assertEquals(0, progress(row(1, 40, "TRIGGER_UNLOCK_TRANS_POINT", "2", "1", "5,6")));
        assertEquals(0, progress(row(1, 1, "TRIGGER_GROUP_NOTIFY", "101")));
        // Mondstadt's statue is at level 10, Liyue's at 4.
        assertEquals(1, progress(row(1, 1, "TRIGGER_CITY_LEVEL_UP", "1", "10")));
        assertEquals(0, progress(row(1, 1, "TRIGGER_CITY_LEVEL_UP", "2", "10")));
        assertEquals(1, progress(row(1, 1, "TRIGGER_CITY_LEVEL_UP", "6", "4", "43,44,45,46")));
    }

    @Test
    void syncRaisesUnfinishedAchievementsButNeverLowersThem() {
        var rows =
                Map.of(
                        899101, row(899101, 1, "TRIGGER_FINISH_QUEST_AND", "101"),
                        899102, row(899102, 23, "TRIGGER_UNLOCK_TRANS_POINT", "1", "1", "1"),
                        899103, row(899103, 1, "TRIGGER_FINISH_QUEST_AND", "103"));
        withRows(
                rows,
                () -> {
                    var achievements = new TestAchievements();
                    achievements.getAchievement(899102).setCurProgress(7);

                    var targets = AchievementStateSync.targets(achievements, STATE);
                    assertEquals(1, targets.get(899101));
                    // Seven waypoints were already counted; the state only shows five.
                    assertFalse(targets.containsKey(899102));
                    assertFalse(targets.containsKey(899103));

                    achievements.progressBatchQuietly(targets);
                    assertTrue(achievements.isFinished(899101));
                    assertTrue(AchievementStateSync.targets(achievements, STATE).isEmpty());
                });
    }

    @Test
    void aChestCountsOnceForItsRegionsStages() {
        String chests = "70210001;70211101";
        var other = row(899203, 2, "TRIGGER_OPEN_WORLD_CHEST", chests, "2", "5,6");
        var group = "\"groupAchievementIdList\":[899201,899202],";
        var first = groupRow(899201, 2, "TRIGGER_OPEN_WORLD_CHEST", group, chests, "1", "1,2");
        var second = groupRow(899202, 4, "TRIGGER_OPEN_WORLD_CHEST", group, chests, "1", "1,2");
        withRows(
                Map.of(899201, first, 899202, second, 899203, other),
                () -> {
                    var achievements = new TestAchievements();
                    var targets = AchievementStateSync.chestTargets(achievements, 70211101, 2);
                    assertEquals(Map.of(899201, 1), targets);
                    assertTrue(
                            AchievementStateSync.chestTargets(achievements, 70299999, 2).isEmpty());
                    assertEquals(
                            Map.of(899203, 1),
                            AchievementStateSync.chestTargets(achievements, 70210001, 5));
                    assertTrue(
                            AchievementStateSync.chestTargets(achievements, 70210001, 9).isEmpty());
                });
    }

    @Test
    void mondstadtAndLiyueChestsCountToo() {
        // 80037 to 80052 use TRIGGER_OPEN_CHEST_WITH_GADGET_ID, with the same params.
        var liyue =
                row(899301, 200, "TRIGGER_OPEN_CHEST_WITH_GADGET_ID", "70211101", "2", "5,6,7,8,9");
        withRows(
                Map.of(899301, liyue),
                () -> {
                    var achievements = new TestAchievements();
                    assertEquals(
                            Map.of(899301, 1),
                            AchievementStateSync.chestTargets(achievements, 70211101, 6));
                    assertTrue(
                            AchievementStateSync.chestTargets(achievements, 70211101, 2).isEmpty());
                });
    }

    @Test
    void blossomClaimsCountForTheirKind() {
        // 80023 to 80025: "1;3", wealth (1) and revelation (3) blossoms.
        var blossoms = row(899401, 200, "TRIGGER_OPEN_BLOSSOM_CHEST", "1;3");
        withRows(
                Map.of(899401, blossoms),
                () -> {
                    var achievements = new TestAchievements();
                    assertEquals(
                            Map.of(899401, 1), AchievementStateSync.blossomTargets(achievements, 3));
                    assertTrue(AchievementStateSync.blossomTargets(achievements, 2).isEmpty());
                    assertTrue(AchievementStateSync.chestTargets(achievements, 1, 1).isEmpty());
                });
    }

    @Test
    void paramsSplitOnCommasAndSemicolons() {
        assertEquals(Set.of(1, 2), AchievementStateSync.ids(new String[] {"1;2", "3"}, 0));
        assertEquals(Set.of(3, 4), AchievementStateSync.ids(new String[] {"", "", "3,4"}, 2));
        assertEquals(Set.of(), AchievementStateSync.ids(new String[] {"x"}, 0));
        assertEquals(Set.of(), AchievementStateSync.ids(new String[] {"1"}, 3));
    }

    private static int progress(AchievementData data) {
        return AchievementStateSync.progress(data, STATE);
    }

    private static AchievementData row(int id, int progress, String trigger, String... params) {
        return groupRow(id, progress, trigger, "", params);
    }

    private static AchievementData groupRow(
            int id, int progress, String trigger, String extra, String... params) {
        var list = new StringBuilder();
        for (String param : params) {
            if (list.length() > 0) list.append(',');
            list.append('"').append(param).append('"');
        }
        return new Gson()
                .fromJson(
                        """
                        {"id":%d,"progress":%d,%s
                        "triggerConfig":{"triggerType":"%s","paramList":[%s]}}
                        """
                                .formatted(id, progress, extra, trigger, list),
                        AchievementData.class);
    }

    private static void withRows(Map<Integer, AchievementData> rows, Runnable test) {
        var data = GameData.getAchievementDataMap();
        var previous = new HashMap<Integer, AchievementData>();
        rows.forEach((id, row) -> previous.put(id, data.put(id.intValue(), row)));
        try {
            test.run();
        } finally {
            previous.forEach((id, old) -> {
                if (old == null) data.remove(id.intValue());
                else data.put(id.intValue(), old);
            });
        }
    }

    private static final class TestAchievements extends Achievements {
        TestAchievements() {
            super(null, 1, new Player(), new HashMap<>(), 0, new ArrayList<>());
        }

        @Override
        public void save() {}
    }
}
