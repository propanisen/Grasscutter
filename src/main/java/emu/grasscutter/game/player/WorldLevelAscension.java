package emu.grasscutter.game.player;

import java.util.function.IntPredicate;

/**
 * The World Level a player has, as the game's own guide puts it: it rises with the Adventure Rank,
 * but at Adventure Rank 25, 35, 45, 50 and 58 only after the Ascension Quest of that rank.
 *
 * <p>The Ascension Quests are the domain trials of the 25000 quest series: 25001 (rank 25), 25005
 * (35), 25009 (45), 25011 (50) and 25015 (58). Each one is done when its last step, finishing the
 * domain, is. A World Level the player lowered stays until a higher one is unlocked.
 */
final class WorldLevelAscension {
    /** World Level that needs a quest, and the last step of that Ascension Quest. */
    static final int[][] GATES = {
        {2, 2500102}, {4, 2500502}, {6, 2500902}, {7, 2501102}, {9, 2501502},
    };

    private WorldLevelAscension() {}

    /** World Level the Adventure Rank unlocks, before the Ascension Quests. */
    static int byRank(int rank) {
        if (rank >= 58) return 9;
        if (rank >= 55) return 8;
        if (rank >= 50) return 7;
        if (rank >= 45) return 6;
        if (rank >= 40) return 5;
        if (rank >= 35) return 4;
        if (rank >= 30) return 3;
        if (rank >= 25) return 2;
        if (rank >= 20) return 1;
        return 0;
    }

    /** Highest World Level the finished Ascension Quests allow. */
    static int cap(IntPredicate subQuestFinished) {
        for (int[] gate : GATES) {
            if (!subQuestFinished.test(gate[1])) return gate[0] - 1;
        }
        return 9;
    }

    /** World Level the player is allowed, from rank and quests. */
    static int allowed(int rank, IntPredicate subQuestFinished) {
        return Math.min(byRank(rank), cap(subQuestFinished));
    }

    /**
     * The World Level to set: down to what is allowed, up only when a level was newly unlocked, so
     * a level the player lowered stays. {@code unlockedBefore} below 0 means not known yet.
     */
    static int next(int current, int unlockedBefore, int allowed) {
        if (current > allowed) return allowed;
        int before = unlockedBefore < 0 ? current : unlockedBefore;
        return allowed > before ? allowed : current;
    }

    /**
     * Whether the World Level menu may go from {@code current} to {@code expected}: one level below
     * the highest unlocked one, or back up to it.
     */
    static boolean mayAdjust(int current, int expected, int allowed) {
        return expected != current
                && expected >= 0
                && (expected == allowed || expected == allowed - 1);
    }
}
