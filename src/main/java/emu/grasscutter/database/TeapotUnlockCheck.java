package emu.grasscutter.database;

import static com.mongodb.client.model.Filters.*;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Updates;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.player.PlayerProgressManager;
import java.util.ArrayList;

/**
 * Opens the teapot features at server start for saved players who finished the teapot quest before
 * the server handed them out. Runs before anyone can log in, so no loaded player is overwritten.
 */
public final class TeapotUnlockCheck {
    private TeapotUnlockCheck() {}

    public static void run() {
        try {
            long changed = run(DatabaseManager.getGameDatabase());
            if (changed > 0) {
                Grasscutter.getLogger()
                        .info("Teapot unlocks added for {} saved player(s).", changed);
            }
        } catch (RuntimeException exception) {
            // The same check runs at every login, so the server can start without it.
            Grasscutter.getLogger().warn("Could not check the teapot unlocks.", exception);
        }
    }

    private static long run(MongoDatabase database) {
        var owners = new ArrayList<Integer>();
        database.getCollection("quests")
                .distinct(
                        "ownerUid",
                        and(
                                eq("parentQuestId", PlayerProgressManager.TEAPOT_QUEST),
                                eq("state", "PARENT_QUEST_STATE_FINISHED")),
                        Integer.class)
                .into(owners);
        if (owners.isEmpty()) return 0;

        var players = database.getCollection("players");
        var changed = new java.util.HashSet<Integer>();
        for (int state : PlayerProgressManager.TEAPOT_OPEN_STATES) {
            String field = "openStates." + state;
            var missing = and(in("_id", owners), or(exists(field, false), eq(field, 0)));
            players.distinct("_id", missing, Integer.class).into(changed);
            players.updateMany(missing, Updates.set(field, 1));
        }
        return changed.size();
    }
}
