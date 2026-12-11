package emu.grasscutter.game.quest;

import com.mongodb.client.MongoClients;
import emu.grasscutter.config.Configuration;
import emu.grasscutter.database.*;
import emu.grasscutter.game.player.Player;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
import org.bson.Document;

/**
 * Saves the state of a story walk's player and loads it again, so a later walk can go on where an
 * earlier one stopped instead of playing the story again from the prologue.
 *
 * <p>A snapshot is a copy of the walk's throwaway database (player, quests, items, characters) kept
 * in its own database, {@code grasscutter_storywalk_snapshot_<name>}. A walk that resumes copies it
 * into its own throwaway database and loads the player the way a login does.
 */
final class StoryWalkSnapshot {
    static final String PREFIX = "grasscutter_storywalk_snapshot_";
    private static final String META = "storywalk_snapshot";
    private static final String JOURNAL = "storywalk_journal";

    /** What a snapshot says about the walks it comes from. */
    record Meta(String name, String savedAt, String startedFrom, int steps, int rank) {}

    private StoryWalkSnapshot() {}

    static String database(String name) {
        if (name == null || !name.matches("[A-Za-z0-9_-]{1,40}")) {
            throw new IllegalArgumentException(
                    "snapshot name must be 1-40 of [A-Za-z0-9_-]: " + name);
        }
        return PREFIX + name;
    }

    /** The snapshot's description, or {@code null} if there is no such snapshot. */
    static Meta meta(String name) {
        try (var client = MongoClients.create(Configuration.DATABASE.game.connectionUri)) {
            var doc = client.getDatabase(database(name)).getCollection(META).find().first();
            if (doc == null) return null;
            return new Meta(
                    name,
                    doc.getString("savedAt"),
                    doc.getString("startedFrom"),
                    doc.getInteger("steps", 0),
                    doc.getInteger("rank", 0));
        }
    }

    /** Copies the snapshot into the walk's database; call before the player is loaded. */
    static Meta restore(String name, String walkDatabase) {
        var meta = meta(name);
        if (meta == null) throw new IllegalStateException("no story walk snapshot named " + name);
        copy(database(name), walkDatabase);
        return meta;
    }

    /**
     * Loads the saved player into {@code player}, a fresh player with the same uid, the way a login
     * does: the player's own fields, then characters, items and quests.
     */
    static void load(Player player) throws ReflectiveOperationException {
        var saved = DatabaseHelper.getPlayerByUid(player.getUid());
        if (saved == null) {
            throw new IllegalStateException("the snapshot has no player " + player.getUid());
        }
        copyPersistedFields(saved, player);
        var onLoad = Player.class.getDeclaredMethod("onLoad");
        onLoad.setAccessible(true);
        onLoad.invoke(player);
        player.getAvatars().loadFromDatabase();
        player.getInventory().loadFromDatabase();
        player.getQuestManager().loadFromDatabase();
        player.getPlayerProgress().setPlayer(player);
    }

    /**
     * Writes the player's current state to the walk's database and copies that database into the
     * snapshot, replacing an older snapshot of the same name.
     */
    static void save(Player player, String walkDatabase, Meta meta, Map<Integer, String> journal)
            throws Exception {
        awaitDatabaseWrites();
        var store = DatabaseManager.getGameDatastore();
        // The walk's player is a subclass the database does not map; save a plain copy of it.
        var plain = newPlainPlayer();
        copyPersistedFields(player, plain);
        store.save(plain);
        for (var main : player.getQuestManager().getMainQuests().values()) store.save(main);
        for (var avatar : player.getAvatars()) {
            if (!avatar.isTrialAvatar()) store.save(avatar);
        }
        for (var item : player.getInventory()) store.save(item);
        awaitDatabaseWrites();

        var target = database(meta.name());
        copy(walkDatabase, target);
        try (var client = MongoClients.create(Configuration.DATABASE.game.connectionUri)) {
            client.getDatabase(target)
                    .getCollection(META)
                    .insertOne(
                            new Document("savedAt", meta.savedAt())
                                    .append("startedFrom", meta.startedFrom())
                                    .append("steps", meta.steps())
                                    .append("rank", meta.rank()));
            var steps = new ArrayList<Document>();
            int index = 0;
            for (var entry : journal.entrySet()) {
                steps.add(
                        new Document("i", index++)
                                .append("sub", entry.getKey())
                                .append("how", entry.getValue()));
            }
            if (!steps.isEmpty())
                client.getDatabase(target).getCollection(JOURNAL).insertMany(steps);
        }
    }

    /** The finished steps of all walks of the snapshot, in the order they finished. */
    static LinkedHashMap<Integer, String> journal(String name) {
        var journal = new LinkedHashMap<Integer, String>();
        try (var client = MongoClients.create(Configuration.DATABASE.game.connectionUri)) {
            for (var doc :
                    client.getDatabase(database(name))
                            .getCollection(JOURNAL)
                            .find()
                            .sort(new Document("i", 1))) {
                journal.put(doc.getInteger("sub"), doc.getString("how"));
            }
        }
        return journal;
    }

    @SuppressWarnings("deprecation")
    private static Player newPlainPlayer() {
        return new Player();
    }

    /** The fields the database keeps; the rest belongs to the running session. */
    static void copyPersistedFields(Player from, Player to) throws IllegalAccessException {
        for (Field field : Player.class.getDeclaredFields()) {
            int modifiers = field.getModifiers();
            if (Modifier.isStatic(modifiers) || Modifier.isTransient(modifiers)) continue;
            if (field.isAnnotationPresent(dev.morphia.annotations.Transient.class)) continue;
            field.setAccessible(true);
            field.set(to, field.get(from));
        }
    }

    /** Waits until the server's queued database writes are done. */
    private static void awaitDatabaseWrites() throws Exception {
        for (var executor :
                List.of(
                        DatabaseHelper.getEventExecutor(),
                        DatabaseHelper.getEventExecutorItem(),
                        DatabaseHelper.getEventExecutorGroup())) {
            var pool = (ThreadPoolExecutor) executor;
            for (int i = 0;
                    i < 600 && (pool.getActiveCount() > 0 || !pool.getQueue().isEmpty());
                    i++) {
                Thread.sleep(100);
            }
        }
    }

    /** Replaces database {@code to} with a copy of database {@code from}. */
    private static void copy(String from, String to) {
        try (var client = MongoClients.create(Configuration.DATABASE.game.connectionUri)) {
            var source = client.getDatabase(from);
            var target = client.getDatabase(to);
            target.drop();
            for (var name : source.listCollectionNames()) {
                if (name.equals(META) || name.equals(JOURNAL)) continue;
                var batch = new ArrayList<Document>();
                var out = target.getCollection(name);
                for (var doc : source.getCollection(name).find()) {
                    batch.add(doc);
                    if (batch.size() == 1000) {
                        out.insertMany(batch);
                        batch.clear();
                    }
                }
                if (!batch.isEmpty()) out.insertMany(batch);
            }
        }
    }
}
