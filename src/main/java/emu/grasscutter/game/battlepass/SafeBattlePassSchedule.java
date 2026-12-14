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
    /** The season of game version 7.2. The client draws the pass from its own data for it. */
    public static final int SCHEDULE_ID = 7200;

    /** Level bands of ten levels each; the client wants one plan option per band. */
    public static final int LEVEL_BANDS = 5;

    /** Reward plans 1 to 4 of BattlePassRewardPlanExcelConfigData. */
    public static final int REWARD_PLANS = 4;

    /** Start of the first season, 2026-07-31 20:00 UTC. */
    public static final int FIRST_BEGIN_TIME = 1785528000;

    /** A season lasts six weekly cycles, as {@code cycleList} of schedule 6700 says. */
    public static final int SEASON_SECONDS = 6 * 7 * 24 * 3600;

    /** Whether every reward plan carries the ENGHPDCKACD flag, or only the selected one. */
    private static volatile boolean flagAllPlans = false;

    /**
     * Test switch for the plan options' FBHFDJJIDBD number, set with {@code battlepass planmode}: 0
     * sends 0, 1 sends the option's own plan (1 to 4), 2 sends one option per level band (five
     * options, each with the selected plan, FBHFDJJIDBD 1 to 5 and the flag off).
     */
    private static volatile int planMode = 2;

    /** Season sent to the client, see the test switch {@code battlepass schedule}. */
    private static volatile int scheduleId = SCHEDULE_ID;

    private SafeBattlePassSchedule() {}


    public static int getScheduleId() {
        return scheduleId;
    }

    public static void setScheduleId(int value) {
        if (value <= 0) throw new IllegalArgumentException("schedule must be above 0");
        scheduleId = value;
    }

    /** The plan beside the schedule: left out when the level bands name the plans. */
    public static int notifyPlan(emu.grasscutter.game.player.Player player) {
        return planMode == 2 ? 0 : Math.max(1, BattlePassCompatHelper.getSelectedPlan(player));
    }

    public static int getPlanMode() {
        return planMode;
    }

    public static void setPlanMode(int value) {
        if (value < 0 || value > 2)
            throw new IllegalArgumentException("planmode must be 0, 1 or 2");
        planMode = value;
    }

    public static boolean isFlagAllPlans() {
        return flagAllPlans;
    }

    public static void setFlagAllPlans(boolean value) {
        flagAllPlans = value;
    }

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
                        .setIsViewed(battlePassManager == null || battlePassManager.isViewed())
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
                        .setScheduleId(scheduleId)
                        .setBeginTime(beginTime)
                        .setLevel(level)
                        .setPoint(point)
                        .setCurCyclePoints(cyclePoints)
                        .setPaidPlatformFlags(paid ? 3 : 0)
                        // The paid pass counts as the bigger purchase too, so that the client has
                        // no upgrade left to offer.
                        .setIsExtraPaidRewardTaken(paid);

        // With this flag, and without products to buy, the client lets the player choose a reward
        // plan (tested in the game 2026-12-14 with both together).
        // Sent after a plan was chosen, it opened the plan window every time.
        if (paid) {
            builder.setJIPEKMKKHOI(battlePassManager == null || !battlePassManager.hasSelectedPlan())
                    .clearProductInfo();
        }

        // Offer every reward plan; only the selected one carries the flag, as the 7.1 code did
        // with false for the plans that are not chosen.
        int selected =
                battlePassManager != null ? battlePassManager.getSelectedPlan() : 1;
        int mode = planMode;
        if (mode == 2) {
            for (int i = 1; i <= LEVEL_BANDS; i++) {
                builder.addRewardPlanOptionList(
                        _BattlePassRewardPlanOption.newBuilder()
                                .setBattlePassPlan(selected)
                                .setFBHFDJJIDBD(i)
                                .setENGHPDCKACD(flagAllPlans)
                                .build());
            }
        } else {
            for (int option = 1; option <= REWARD_PLANS; option++) {
                builder.addRewardPlanOptionList(
                        _BattlePassRewardPlanOption.newBuilder()
                                .setBattlePassPlan(option)
                                .setFBHFDJJIDBD(mode == 1 ? option : 0)
                                .setENGHPDCKACD(flagAllPlans || option == selected)
                                .build());
            }
        }

        if (battlePassManager != null && battlePassManager.getTakenRewards() != null) {
            for (BattlePassReward reward : battlePassManager.getTakenRewards().values()) {
                if (reward == null || !paid && reward.isPaid()) continue;
                // The client looks for the ids of the plan it shows.
                builder.addRewardTakenList(
                        reward.toProto().toBuilder()
                                .setRewardId(
                                        BattlePassCompatHelper.rewardInPlan(
                                                reward.getLevel(),
                                                reward.getRewardId(),
                                                selected)));
            }
        }
        return builder.build();
    }
}
