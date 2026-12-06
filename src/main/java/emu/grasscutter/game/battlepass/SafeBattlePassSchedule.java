package emu.grasscutter.game.battlepass;

import com.google.protobuf.UnknownFieldSet;
import emu.grasscutter.net.proto.BattlePassCycleOuterClass.BattlePassCycle;
import emu.grasscutter.net.proto.BattlePassProductOuterClass.BattlePassProduct;
import emu.grasscutter.net.proto.BattlePassRewardPlanOption._BattlePassRewardPlanOption;
import emu.grasscutter.net.proto.BattlePassScheduleOuterClass.BattlePassSchedule;
import emu.grasscutter.net.proto.BattlePassUnlockStatusOuterClass.BattlePassUnlockStatus;
import emu.grasscutter.utils.GameDay;
import java.time.Instant;

/** Builds the compatibility schedule with generated protobuf classes only. */
public final class SafeBattlePassSchedule {
    /**
     * The newest schedule in the 7.2 data. The client draws the reward track from its own data for
     * this schedule.
     */
    public static final int SCHEDULE_ID = 7100;

    /** Reward plans 1 to 4 of BattlePassRewardPlanExcelConfigData. */
    public static final int REWARD_PLANS = 4;

    /** Start of the first season, 2026-07-31 20:00 UTC. */
    public static final int FIRST_BEGIN_TIME = 1785528000;

    /** A season lasts six weekly cycles, as {@code cycleList} of schedule 6700 says. */
    public static final int SEASON_SECONDS = 6 * 7 * 24 * 3600;

    /**
     * The numbers in 1 to 15 that no known 7.2 field uses. The three fields whose 7.2 numbers are
     * unknown (JIPEKMKKHOI, cur_cycle_points, paid_platform_flags) must sit on these.
     */
    static final int[] FREE_NUMBERS = {7, 8, 14};

    /** The six ways to put the three unknown fields on {@link #FREE_NUMBERS}, as indexes. */
    static final int[][] LAYOUTS = {
        {0, 1, 2}, {0, 2, 1}, {1, 0, 2}, {1, 2, 0}, {2, 0, 1}, {2, 1, 0}
    };

    /**
     * Test switch for the 7.2 client, set with {@code battlepass variant}: 0 leaves the three
     * fields out, 1 to 6 picks a layout from {@link #LAYOUTS}.
     */
    private static volatile int variant = 0;

    /** Whether every reward plan carries the ENGHPDCKACD flag, or only the selected one. */
    private static volatile boolean flagAllPlans = false;

    private SafeBattlePassSchedule() {}

    public static int getVariant() {
        return variant;
    }

    public static void setVariant(int value) {
        if (value < 0 || value > LAYOUTS.length) {
            throw new IllegalArgumentException("variant must be 0 to " + LAYOUTS.length);
        }
        variant = value;
    }

    public static boolean isFlagAllPlans() {
        return flagAllPlans;
    }

    public static void setFlagAllPlans(boolean value) {
        flagAllPlans = value;
    }

    /** Human-readable layout of a variant, for the command output. */
    public static String describe(int value) {
        if (value == 0) return "the three fields are not sent";
        int[] layout = LAYOUTS[value - 1];
        return "JIPEKMKKHOI="
                + FREE_NUMBERS[layout[0]]
                + ", cur_cycle_points="
                + FREE_NUMBERS[layout[1]]
                + ", paid_platform_flags="
                + FREE_NUMBERS[layout[2]];
    }

    /** The three unknown fields as raw wire fields on the numbers the variant picks. */
    static UnknownFieldSet unknownFields(int value, int cyclePoints, boolean paid) {
        if (value == 0) return UnknownFieldSet.getDefaultInstance();
        int[] layout = LAYOUTS[value - 1];
        long[] values = {1L, cyclePoints, paid ? 3L : 0L};
        var fields = UnknownFieldSet.newBuilder();
        for (int i = 0; i < 3; i++) {
            fields.addField(
                    FREE_NUMBERS[layout[i]],
                    UnknownFieldSet.Field.newBuilder().addVarint(values[i]).build());
        }
        return fields.build();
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
                        .setPoint(point)
                        .setUnknownFields(unknownFields(variant, cyclePoints, paid));

        // Offer every reward plan; only the selected one carries the flag, as the 7.1 code did
        // with false for the plans that are not chosen.
        int selected =
                battlePassManager != null
                        ? BattlePassCompatHelper.getSelectedPlan(battlePassManager.getPlayer())
                        : 1;
        for (int option = 1; option <= REWARD_PLANS; option++) {
            builder.addRewardPlanOptionList(
                    _BattlePassRewardPlanOption.newBuilder()
                            .setBattlePassPlan(option)
                            .setENGHPDCKACD(flagAllPlans || option == selected)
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
