package emu.grasscutter.game.battlepass;

import emu.grasscutter.net.proto.BattlePassCycleOuterClass.BattlePassCycle;
import emu.grasscutter.net.proto.BattlePassProductOuterClass.BattlePassProduct;
import emu.grasscutter.net.proto.BattlePassRewardPlanOption._BattlePassRewardPlanOption;
import emu.grasscutter.net.proto.BattlePassScheduleOuterClass.BattlePassSchedule;
import emu.grasscutter.net.proto.BattlePassUnlockStatusOuterClass.BattlePassUnlockStatus;
import emu.grasscutter.utils.GameDay;
import java.time.Instant;

/** Builds the compatibility schedule with generated protobuf classes only. */
public final class SafeBattlePassSchedule {
    public static final int SCHEDULE_ID = 6700;

    /** Start of the first season, 2026-07-31 20:00 UTC. */
    public static final int FIRST_BEGIN_TIME = 1785528000;

    /** A season lasts six weekly cycles, as {@code cycleList} of schedule 6700 says. */
    public static final int SEASON_SECONDS = 6 * 7 * 24 * 3600;

    private SafeBattlePassSchedule() {}

    /**
     * Start of the season that runs at {@code now}. Seasons follow each other without a gap, so the
     * Battle Pass never runs out; each new season starts the pass from level 0.
     */
    public static int seasonBegin(long now) {
        long seasons = Math.max(0, Math.floorDiv(now - FIRST_BEGIN_TIME, SEASON_SECONDS));
        return (int) (FIRST_BEGIN_TIME + seasons * SEASON_SECONDS);
    }

    public static int seasonEnd(long now) {
        return seasonBegin(now) + SEASON_SECONDS - 1;
    }

    public static BattlePassSchedule build(BattlePassManager battlePassManager) {
        return build(battlePassManager, Instant.now().getEpochSecond());
    }

    static BattlePassSchedule build(BattlePassManager battlePassManager, long now) {
        int level = battlePassManager != null ? battlePassManager.getLevel() : 0;
        int point = battlePassManager != null ? battlePassManager.getPoint() : 0;
        int cyclePoints = battlePassManager != null ? battlePassManager.getCyclePoints() : 0;
        boolean paid = battlePassManager != null && battlePassManager.isPaid();
        int plan =
                battlePassManager != null && battlePassManager.getPlayer() != null
                        ? Math.max(
                                1,
                                BattlePassCompatHelper.getSelectedPlan(
                                        battlePassManager.getPlayer()))
                        : 1;

        int beginTime = seasonBegin(now);
        int endTime = seasonEnd(now);
        long activeTime = Math.clamp(now, beginTime, endTime);
        int cycleStart = (int) Math.max(beginTime, GameDay.weeklyResetTime(activeTime));
        int cycleEnd = (int) Math.min(endTime, GameDay.nextWeeklyResetTime(activeTime) - 1);

        BattlePassProduct product =
                BattlePassProduct.newBuilder()
                        // Legacy 6.x fields retained for clients that still read them.
                        .setNormalProductId("201")
                        .setExtraProductId("202")
                        .setUpgradeProductId("203")
                        .build();

        BattlePassSchedule.Builder builder =
                BattlePassSchedule.newBuilder()
                        .setProductInfo(product)
                        .setIsViewed(true)
                        .setUnlockStatus(
                                paid
                                        ? BattlePassUnlockStatus
                                                .BattlePassUnlockStatus_BATTLE_PASS_UNLOCK_PAID
                                        : BattlePassUnlockStatus
                                                .BattlePassUnlockStatus_BATTLE_PASS_UNLOCK_FREE)
                        .setEndTime(endTime)
                        .setCurCycle(
                                BattlePassCycle.newBuilder()
                                        .setBeginTime(cycleStart)
                                        .setEndTime(cycleEnd)
                                        .setCycleIdx(1)
                                        .build())
                        .setScheduleId(SCHEDULE_ID)
                        .setBeginTime(beginTime)
                        .setLevel(level)
                        .setPaidPlatformFlags(paid ? 3 : 0)
                        .setCurCyclePoints(cyclePoints)
                        .setPoint(point);

        for (int i = 1; i <= 5; i++) {
            builder.addRewardPlanOptionList(
                    _BattlePassRewardPlanOption.newBuilder()
                            .setBattlePassPlan(plan)
                            .setFBHFDJJIDBD(i)
                            .setENGHPDCKACD(false)
                            .build());
        }

        if (battlePassManager != null && battlePassManager.getTakenRewards() != null) {
            for (BattlePassReward reward : battlePassManager.getTakenRewards().values()) {
                if (reward == null || !paid && reward.isPaid()) continue;
                builder.addRewardTakenList(reward.toProto());
            }
        }
        return builder.build();
    }
}
