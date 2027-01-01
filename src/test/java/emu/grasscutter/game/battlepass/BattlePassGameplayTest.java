package emu.grasscutter.game.battlepass;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;
import static emu.grasscutter.game.props.BattlePassMissionStatus.*;
import static emu.grasscutter.game.props.WatcherTriggerType.*;
import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.GameConstants;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.BattlePassMissionData;
import emu.grasscutter.game.dailytask.DailyTask;
import emu.grasscutter.game.dailytask.DailyTaskManager;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.PlayerProperty;
import emu.grasscutter.game.props.WatcherTriggerType;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.proto.BattlePassAllDataNotifyOuterClass.BattlePassAllDataNotify;
import emu.grasscutter.server.packet.send.PacketBattlePassAllDataNotify;
import emu.grasscutter.utils.JsonUtils;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ServerResourceFixture.class)
class BattlePassGameplayTest {
    @Test
    void configuredScheduleMissionIsShownAndCanEarnPoints() throws Exception {
        var definitions = GameData.getBattlePassMissionDataMap();
        var current = seasonMission(40011, SafeBattlePassSchedule.SCHEDULE_ID);
        var previous = seasonMission(49998, 2701);
        var originalCurrent = definitions.put(current.getId(), current);
        var originalPrevious = definitions.put(previous.getId(), previous);
        try {
            var player = new RecordingPlayer();
            var pass = player.getBattlePassManager();

            var data =
                    BattlePassAllDataNotify.parseFrom(
                            new PacketBattlePassAllDataNotify(player).getData());
            var visible =
                    data.getMissionListList().stream()
                            .map(mission -> mission.getMissionId())
                            .toList();
            assertTrue(visible.contains(40011));
            assertFalse(visible.contains(49998));

            new BattlePassSystem(null).triggerMission(player, TRIGGER_GACHA_NUM, 0, 50);
            assertEquals(MISSION_STATUS_FINISHED, pass.loadMissionById(40011).getStatus());
            assertFalse(pass.hasMission(49998));
            pass.loadMissionById(49998).setStatus(MISSION_STATUS_FINISHED);

            pass.takeMissionPoint(List.of(49998, 40011));
            assertEquals(MISSION_STATUS_POINT_TAKEN, pass.loadMissionById(40011).getStatus());
            assertEquals(MISSION_STATUS_FINISHED, pass.loadMissionById(49998).getStatus());
        } finally {
            if (originalCurrent == null) definitions.remove(current.getId());
            else definitions.put(current.getId(), originalCurrent);
            if (originalPrevious == null) definitions.remove(previous.getId());
            else definitions.put(previous.getId(), originalPrevious);
        }
    }

    @Test
    void seasonVideoIsMarkedViewedInTheNotifyItself() throws Exception {
        var player = new RecordingPlayer();
        var pass = player.getBattlePassManager();
        for (boolean viewed : new boolean[] {false, true}) {
            if (viewed) pass.updateViewed();
            var data =
                    BattlePassAllDataNotify.parseFrom(
                            new PacketBattlePassAllDataNotify(player).getData());
            assertEquals(viewed, data.getIsViewed());
            assertEquals(viewed, data.getCurSchedule().getIsViewed());
        }
    }

    @Test
    void missionsLoadedAfterTheSystemWasBuiltStillCount() {
        var definitions = GameData.getBattlePassMissionDataMap();
        var system = new BattlePassSystem(null);
        var mission = seasonMission(40012, SafeBattlePassSchedule.SCHEDULE_ID);
        var original = definitions.put(mission.getId(), mission);
        try {
            var player = new RecordingPlayer();
            system.triggerMission(player, TRIGGER_GACHA_NUM, 0, 50);
            assertFalse(player.getBattlePassManager().hasMission(40012));

            system.loadTriggers();
            system.triggerMission(player, TRIGGER_GACHA_NUM, 0, 50);
            assertEquals(
                    MISSION_STATUS_FINISHED,
                    player.getBattlePassManager().loadMissionById(40012).getStatus());
        } finally {
            if (original == null) definitions.remove(mission.getId());
            else definitions.put(mission.getId(), original);
        }
    }

    @Test
    void seasonPointsLeaveTheWeeklyAllowanceAvailable() {
        var pass = new BattlePassManager();
        int cap = GameConstants.BATTLE_PASS_POINT_PER_WEEK;
        pass.addPointsDirectly(cap - 100, true);
        pass.addPointsDirectly(1200, false);
        assertEquals(cap - 100, pass.getCyclePoints());
        pass.addPointsDirectly(500, true);
        assertEquals(cap, pass.getCyclePoints());
        assertEquals(
                cap + 1200,
                pass.getLevel() * GameConstants.BATTLE_PASS_POINT_PER_LEVEL + pass.getPoint());
    }

    @Test
    void missionCycleSwitchesAtTheShanghaiWeeklyReset() {
        long mondayReset = OffsetDateTime.parse("2026-10-26T04:00:00+08:00").toEpochSecond();
        var before = SafeBattlePassSchedule.build(null, mondayReset - 1).getCurCycle();
        var after = SafeBattlePassSchedule.build(null, mondayReset).getCurCycle();

        assertEquals(mondayReset - 1, before.getEndTime());
        assertEquals(mondayReset, after.getBeginTime());
        assertEquals(mondayReset + 7 * 24 * 3600 - 1, after.getEndTime());
    }

    @Test
    void seasonsFollowEachOtherSoThePassNeverRunsOut() {
        long first = SafeBattlePassSchedule.FIRST_BEGIN_TIME;
        long season = SafeBattlePassSchedule.SEASON_SECONDS;
        // 2026-12-06, a week after the first fixed schedule had ended.
        long now = OffsetDateTime.parse("2026-12-06T12:00:00Z").toEpochSecond();
        var schedule = SafeBattlePassSchedule.build(null, now);

        assertTrue(schedule.getBeginTime() <= now && now <= schedule.getEndTime());
        assertEquals(first + 3 * season, schedule.getBeginTime());
        assertEquals(first + 4 * season - 1, schedule.getEndTime());
        assertTrue(schedule.getCurCycle().getEndTime() <= schedule.getEndTime());
        assertEquals(
                schedule.getEndTime() + 1,
                SafeBattlePassSchedule.build(null, schedule.getEndTime() + 1L).getBeginTime());
    }

    @Test
    void everyLevelBandNamesItsRewardPlan() {
        var schedule = SafeBattlePassSchedule.build(null, 0L);
        var options = schedule.getRewardPlanOptionListList();

        assertEquals(SafeBattlePassSchedule.SCHEDULE_ID, schedule.getScheduleId());
        assertEquals(SafeBattlePassSchedule.LEVEL_BANDS, options.size());
        for (int band = 1; band <= options.size(); band++) {
            var option = options.get(band - 1);
            assertEquals(band, option.getFBHFDJJIDBD());
            assertEquals(1, option.getBattlePassPlan());
            assertFalse(option.getENGHPDCKACD());
        }
    }

    @Test
    void planModesChangeThePlanOptions() {
        try {
            SafeBattlePassSchedule.setPlanMode(1);
            var options = SafeBattlePassSchedule.build(null, 0L).getRewardPlanOptionListList();
            for (var option : options) {
                assertEquals(option.getBattlePassPlan(), option.getFBHFDJJIDBD());
            }
            SafeBattlePassSchedule.setPlanMode(2);
            options = SafeBattlePassSchedule.build(null, 0L).getRewardPlanOptionListList();
            assertEquals(5, options.size());
            assertEquals(5, options.get(4).getFBHFDJJIDBD());
            assertThrows(
                    IllegalArgumentException.class, () -> SafeBattlePassSchedule.setPlanMode(3));
        } finally {
            SafeBattlePassSchedule.setPlanMode(2);
        }
    }

    @Test
    void thePaidTrackCanBeOpenForEveryone() {
        var pass = new BattlePassManager();
        boolean saved = GAME_OPTIONS.battlePassPaidForAll;
        try {
            GAME_OPTIONS.battlePassPaidForAll = false;
            assertFalse(pass.isPaid());
            GAME_OPTIONS.battlePassPaidForAll = true;
            assertTrue(pass.isPaid());
            // A new season resets the purchase, not the server setting.
            long now = OffsetDateTime.parse("2026-12-06T12:00:00Z").toEpochSecond();
            pass.startSeason(now);
            pass.startSeason(now + SafeBattlePassSchedule.SEASON_SECONDS);
            assertTrue(pass.isPaid());
        } finally {
            GAME_OPTIONS.battlePassPaidForAll = saved;
        }
    }

    @Test
    void aNewSeasonStartsThePassOver() {
        var pass = new BattlePassManager();
        long now = OffsetDateTime.parse("2026-12-06T12:00:00Z").toEpochSecond();
        assertFalse(pass.startSeason(now));
        pass.addPointsDirectly(GameConstants.BATTLE_PASS_POINT_PER_LEVEL * 3, false);
        pass.setPaid(true);
        pass.updateViewed();

        assertFalse(pass.startSeason(now + 3600));
        assertEquals(3, pass.getLevel());

        assertTrue(pass.startSeason(now + SafeBattlePassSchedule.SEASON_SECONDS));
        assertEquals(0, pass.getLevel());
        assertFalse(pass.isPaid());
        assertFalse(pass.isViewed(), "the season video plays again");
    }

    @Test
    void theDailyResetAfterTheLastSeasonDayStartsThePassOver() {
        var player = new RecordingPlayer();
        var pass = player.getBattlePassManager();
        long now = java.time.Instant.now().getEpochSecond();
        pass.startSeason(now - SafeBattlePassSchedule.SEASON_SECONDS);
        pass.addPointsDirectly(GameConstants.BATTLE_PASS_POINT_PER_LEVEL * 3, false);
        pass.updateViewed();

        pass.resetDailyMissions();
        assertEquals(0, pass.getLevel());
        // The season video plays once for the new season.
        assertFalse(pass.isViewed());
        assertEquals(SafeBattlePassSchedule.seasonBegin(now), pass.getSeasonBegin());

        // The season changes exactly at a daily reset, so that reset always sees it.
        long next = SafeBattlePassSchedule.seasonEnd(now) + 1L;
        assertTrue(
                emu.grasscutter.utils.GameDay.date(next)
                        .isAfter(emu.grasscutter.utils.GameDay.date(next - 1)));
    }

    @Test
    void commissionCompletionCountsOnceEvenIfRepeated() {
        var player = new RecordingPlayer();
        var commissions =
                new DailyTaskManager() {
                    @Override
                    public boolean hasCurrentBoard() {
                        return true;
                    }

                    @Override
                    public void save() {}
                };
        commissions.setPlayer(player);
        commissions
                .getDailyTasks()
                .add(JsonUtils.decode("{\"taskId\":10102,\"finishProgress\":3}", DailyTask.class));

        assertTrue(commissions.finishDailyTask(10102));
        assertFalse(commissions.finishDailyTask(10102));
        assertFalse(commissions.finishDailyTask(10103));
        assertEquals(List.of(new Trigger(TRIGGER_DAILY_TASK, 0, 1)), player.triggers);
    }

    @Test
    void resinCountsWhenPaidAndWhenTheServerTakesNone() {
        var options = GAME_OPTIONS.resinOptions;
        boolean previous = options.resinUsage;
        var definitions = GameData.getBattlePassMissionDataMap();
        var resin =
                JsonUtils.decode(
                        """
                        {"id":72004,"addPoint":225,"progress":150,
                        "triggerConfig":{"triggerType":"TRIGGER_CONSUME_RESIN","paramList":["","","",""]}}
                        """,
                        BattlePassMissionData.class);
        resin.onLoad();
        var original = definitions.put(resin.getId(), resin);
        var player = new RecordingPlayer();
        player.missionSystem = new BattlePassSystem(null);
        player.getProperties().put(PlayerProperty.PROP_PLAYER_RESIN.getId(), 80);
        try {
            options.resinUsage = true;
            player.missionSystem.triggerMission(player, TRIGGER_COST_MATERIAL, 202, 100);
            assertFalse(player.getBattlePassManager().hasMission(resin.getId()));
            assertTrue(player.getResinManager().useResin(20));
            assertEquals(60, player.getProperty(PlayerProperty.PROP_PLAYER_RESIN));
            assertFalse(player.getResinManager().useResin(61));
            options.resinUsage = false;
            assertTrue(player.getResinManager().useResin(20));
            // With resin switched off nothing is taken, but the mission still has to end.
            assertEquals(60, player.getProperty(PlayerProperty.PROP_PLAYER_RESIN));
            var spent = new Trigger(TRIGGER_COST_MATERIAL, 106, 20);
            assertEquals(List.of(spent, spent), player.triggers);
            assertEquals(
                    40, player.getBattlePassManager().loadMissionById(resin.getId()).getProgress());
        } finally {
            options.resinUsage = previous;
            if (original == null) definitions.remove(resin.getId());
            else definitions.put(resin.getId(), original);
        }
    }

    /** The tasks of the game data that a player can do for good, without an event. */
    @Test
    void everyTaskOfTheGameDataHasATrigger() {
        for (var name :
                List.of(
                        "TRIGGER_FINISH_BLOSSOM_PROGRESS",
                        "TRIGGER_CITY_REPUTATION_FINISH_REQUEST",
                        "TRIGGER_HOME_COIN",
                        "TRIGGER_FURNITURE_MAKE",
                        "TRIGGER_HOME_LIMITED_SHOP_BUY",
                        "TRIGGER_WEEKLY_BOSS_KILL",
                        "TRIGGER_GCG_FINISH_OPTIONAL_WEEK_CHALLENGE",
                        "TRIGGER_ANY_RANK_LEVEL_RELIQUARY_UPGRADE_LEVEL",
                        "TRIGGER_ROLE_COMBAT_FINISH_ROUND",
                        "TRIGGER_TOWER_STARS_NUM_CROSS_BP_SCHEDULE"))
            assertEquals(name, WatcherTriggerType.getTypeByName(name).name());
    }

    @Test
    void theParameterNamesWhatCounts() {
        var definitions = GameData.getBattlePassMissionDataMap();
        var mission =
                JsonUtils.decode(
                        """
                        {"id":40401,"scheduleId":%d,"addPoint":1200,"progress":30,
                        "refreshType":"BATTLE_PASS_MISSION_REFRESH_SCHEDULE",
                        "triggerConfig":{"triggerType":"TRIGGER_ANY_RANK_LEVEL_RELIQUARY_UPGRADE_LEVEL",
                        "paramList":["5","","",""]}}
                        """
                                .formatted(SafeBattlePassSchedule.SCHEDULE_ID),
                        BattlePassMissionData.class);
        mission.onLoad();
        var original = definitions.put(mission.getId(), mission);
        try {
            var player = new RecordingPlayer();
            player.missionSystem = new BattlePassSystem(null);
            var type = TRIGGER_ANY_RANK_LEVEL_RELIQUARY_UPGRADE_LEVEL;
            BattlePassSystem.count(player, type, 4, 12);
            assertFalse(player.getBattlePassManager().hasMission(40401));
            BattlePassSystem.count(player, type, 5, 12);
            BattlePassSystem.count(player, type, 5, 0);
            assertEquals(
                    12, player.getBattlePassManager().loadMissionById(40401).getProgress());
        } finally {
            if (original == null) definitions.remove(40401);
            else definitions.put(40401, original);
        }
    }

    @Test
    void ordinaryDomainsCount() {
        assertTrue(
                emu.grasscutter.game.dungeons.enums.DungeonType.DUNGEON_DAILY_FIGHT
                        .isCountsToBattlepass());
    }

    private static BattlePassMissionData seasonMission(int id, int scheduleId) {
        var mission =
                JsonUtils.decode(
                        """
                        {"id":%d,"scheduleId":%d,"addPoint":1200,"progress":50,
                        "refreshType":"BATTLE_PASS_MISSION_REFRESH_SCHEDULE",
                        "triggerConfig":{"triggerType":"TRIGGER_GACHA_NUM","paramList":["","","",""]}}
                        """
                                .formatted(id, scheduleId),
                        BattlePassMissionData.class);
        mission.onLoad();
        return mission;
    }

    private record Trigger(WatcherTriggerType type, int param, int amount) {}

    private static final class RecordingPlayer extends Player {
        final List<Trigger> triggers = new ArrayList<>();
        BattlePassSystem missionSystem;
        private final BattlePassManager pass =
                new BattlePassManager(this) {
                    @Override
                    public void triggerMission(WatcherTriggerType type) {
                        triggerMission(type, 0, 1);
                    }

                    @Override
                    public void triggerMission(WatcherTriggerType type, int param, int progress) {
                        triggers.add(new Trigger(type, param, progress));
                        if (missionSystem != null)
                            missionSystem.triggerMission(
                                    RecordingPlayer.this, type, param, progress);
                    }

                    @Override
                    public void save() {}
                };

        @Override
        public BattlePassManager getBattlePassManager() {
            return pass;
        }

        @Override
        public void sendPacket(BasePacket packet) {}
    }

    @Test
    void rewardPlanIsAskedOncePerSeasonUnlessThePlayerKeepsIt() {
        var pass = new BattlePassManager();
        long now = SafeBattlePassSchedule.FIRST_BEGIN_TIME + 100;
        pass.setPaid(true);
        pass.startSeason(now);
        assertTrue(SafeBattlePassSchedule.build(pass, now).getJIPEKMKKHOI());

        assertTrue(pass.setSelectedPlan(3));
        assertFalse(SafeBattlePassSchedule.build(pass, now).getJIPEKMKKHOI());

        now += SafeBattlePassSchedule.SEASON_SECONDS;
        assertTrue(pass.startSeason(now));
        assertFalse(pass.hasSelectedPlan());

        pass.setSelectedPlan(3);
        pass.setPlanNoRemind(true);
        assertTrue(pass.startSeason(now + SafeBattlePassSchedule.SEASON_SECONDS));
        assertEquals(3, pass.getSelectedPlan());
        assertTrue(pass.hasSelectedPlan());
    }
}
