package emu.grasscutter.game.beyond;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.database.DatabaseHelper;
import emu.grasscutter.game.beyond.BeyondEditorFiles.Kind;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.proto.BeyondLevel.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The levels players have uploaded in the game's own editor. An upload first lies next to the file
 * of the Wonderland and only becomes the version for everybody when its builder publishes it.
 */
public final class BeyondEditorLevels {
    /** As many as the highest creator level has in the game. */
    public static final int MAX_LEVELS = 50;

    private static final String LEVEL = "level";
    private static final String PROJECT = "project";
    private static final String NEW_LEVEL = "new.level";
    private static final String NEW_PROJECT = "new.project";

    /** Everything that can lie next to the file of a Wonderland from the editor. */
    static final List<String> ENDINGS = List.of(LEVEL, PROJECT, NEW_LEVEL, NEW_PROJECT);

    private static final int READY = 2;
    private static final int PUBLISHED = 3;
    private static final int TAKEN_BACK = 4;

    /** The level each player is uploading right now. */
    private static final Map<Integer, Long> uploads = new ConcurrentHashMap<>();

    private BeyondEditorLevels() {}

    public static List<WonderlandLevel> of(Player player) {
        return WonderlandLevels.all().values().stream()
                .filter(level -> level.editor() && BeyondBuildSystem.isBuilder(player, level.guid()))
                .toList();
    }

    /** The own level with this number. */
    public static Optional<WonderlandLevel> own(int uid, long guid) {
        return WonderlandLevels.get(guid)
                .filter(WonderlandLevel::editor)
                .filter(level -> BeyondLevelSystem.record(guid).getBuilder() == uid);
    }

    /** The number for an upload, 0 when it is not allowed. A new level has no number yet. */
    public static long begin(Player player, long guid) {
        if (guid == 0) {
            if (of(player).size() >= MAX_LEVELS) return 0;
            guid = ThreadLocalRandom.current().nextLong(1L << 59, 1L << 60);
        } else if (own(player.getUid(), guid).isEmpty()) return 0;
        uploads.put(player.getUid(), guid);
        return guid;
    }

    /** Keeps the uploaded files. False when something is missing. */
    public static synchronized boolean finish(Player player, long guid) {
        int uid = player.getUid();
        if (!uploads.remove(uid, guid)) return false;
        var level = BeyondEditorFiles.file(uid, Kind.LEVEL);
        var project = BeyondEditorFiles.file(uid, Kind.PROJECT);
        if (level.flatMap(file -> BeyondEditorTrial.numbered(file, guid, 1)).isEmpty()
                || project.isEmpty()) return false;
        try {
            if (WonderlandLevels.get(guid).isEmpty()) create(player, guid);
            Files.write(file(guid, NEW_LEVEL), level.get());
            Files.write(file(guid, NEW_PROJECT), project.get());
            return true;
        } catch (IOException e) {
            Grasscutter.getLogger().warn("Cannot keep the Wonderland {} of the editor", guid, e);
            return false;
        } finally {
            BeyondEditorFiles.close(uid);
        }
    }

    private static void create(Player player, long guid) throws IOException {
        var name = player.getNickname() + " " + (of(player).size() + 1);
        WonderlandLevels.save(
                new WonderlandLevel(
                        guid, 1, name, player.getNickname(), "", "", "Other", List.of(), null,
                        BeyondEditorTrial.START, BeyondEditorTrial.FALL_HEIGHT, List.of(), List.of(),
                        List.of(), List.of(), List.of(), 0, false, false, true));
        var record = BeyondLevelSystem.record(guid);
        record.setBuilder(player.getUid());
        DatabaseHelper.saveWonderlandRecord(record);
    }

    /** Makes the last upload the version for everybody. */
    public static synchronized boolean publish(Player player, long guid) {
        var level = own(player.getUid(), guid);
        try {
            if (level.isEmpty() || !Files.isRegularFile(file(guid, NEW_LEVEL))) return false;
            Files.move(
                    file(guid, NEW_PROJECT),
                    file(guid, PROJECT),
                    StandardCopyOption.REPLACE_EXISTING);
            Files.move(
                    file(guid, NEW_LEVEL), file(guid, LEVEL), StandardCopyOption.REPLACE_EXISTING);
            WonderlandLevels.save(
                    level.get()
                            .withVersion(nextVersion(level.get()))
                            .withPublished(java.time.LocalDate.now().toString()));
            return true;
        } catch (IOException e) {
            Grasscutter.getLogger().warn("Cannot publish the Wonderland {}", guid, e);
            return false;
        }
    }

    /** Takes the level from the list. The builder keeps it as an upload. */
    public static synchronized boolean withdraw(Player player, long guid) {
        if (own(player.getUid(), guid).filter(WonderlandLevels::isPlayable).isEmpty()) return false;
        try {
            for (var part : List.of(LEVEL, PROJECT)) {
                var upload = file(guid, "new." + part);
                if (!Files.isRegularFile(upload)) Files.move(file(guid, part), upload);
                else Files.deleteIfExists(file(guid, part));
            }
            return true;
        } catch (IOException e) {
            Grasscutter.getLogger().warn("Cannot withdraw the Wonderland {}", guid, e);
            return false;
        }
    }

    public static boolean allowCopy(Player player, long guid, boolean allowed) {
        if (own(player.getUid(), guid).isEmpty()) return false;
        var record = BeyondLevelSystem.record(guid);
        record.setAllowCopy(allowed);
        DatabaseHelper.saveWonderlandRecord(record);
        return true;
    }

    /** Deletes an upload. A published level has to be taken back first, as the game also says. */
    public static synchronized boolean delete(Player player, long guid) {
        var level = own(player.getUid(), guid);
        if (level.isEmpty() || WonderlandLevels.isPlayable(level.get())) return false;
        try {
            WonderlandLevels.delete(guid);
            return true;
        } catch (IOException e) {
            Grasscutter.getLogger().warn("Cannot delete the Wonderland {}", guid, e);
            return false;
        }
    }

    /** What the builder has written on the page of the level. */
    public static synchronized void describe(
            WonderlandLevel level, String name, String intro, String description, String category)
            throws IOException {
        WonderlandLevels.save(
                level.withName(name)
                        .withIntro(intro)
                        .withDescription(description)
                        .withCategory(category));
    }

    public static void saveCover(WonderlandLevel level, byte[] picture, String ending)
            throws IOException {
        WonderlandLevels.saveCover(level.guid(), picture, ending);
    }

    static byte[] playFile(WonderlandLevel level) {
        try {
            var file = Files.readAllBytes(file(level.guid(), LEVEL));
            return BeyondEditorTrial.numbered(file, level.guid(), level.version())
                    .orElse(new byte[0]);
        } catch (IOException e) {
            Grasscutter.getLogger().warn("Cannot read the Wonderland {}", level.name(), e);
            return new byte[0];
        }
    }

    /** What the editor builds a level from again, the newest version. */
    public static Optional<byte[]> project(long guid) {
        for (var ending : List.of(NEW_PROJECT, PROJECT)) {
            var file = WonderlandLevels.file(guid, ending).filter(Files::isRegularFile);
            if (file.isEmpty()) continue;
            try {
                return Optional.of(Files.readAllBytes(file.get()));
            } catch (IOException e) {
                Grasscutter.getLogger().warn("Cannot read {}", file.get(), e);
            }
        }
        return Optional.empty();
    }

    /** The entry of the level in the editor's list. */
    public static _BeyondArchive archive(WonderlandLevel level) {
        long guid = level.guid();
        boolean published = WonderlandLevels.isPlayable(level);
        var upload = WonderlandLevels.file(guid, NEW_LEVEL).filter(Files::isRegularFile);
        var part = _BeyondLevelPagePart.getDefaultInstance();
        // The game shows placeholders for a level without the part "ready". Its rules say that there
        // is an upload to publish, and the other part that this upload has been reviewed.
        var ready = _BeyondArchiveReady.newBuilder().setAudit(part);
        var result =
                _BeyondArchive.newBuilder()
                        .setGuid(guid)
                        .setVersion(level.version())
                        .setState(published ? PUBLISHED : wasPublished(level) ? TAKEN_BACK : READY);
        upload.ifPresent(
                file -> {
                    var rules = rules(guid, nextVersion(level), seconds(file));
                    ready.setRules(rules);
                    result.setUpload(
                            _BeyondArchiveUpload.newBuilder().setRules(rules).setAudit(part));
                });
        result.setReady(ready);
        if (published) {
            int time = WonderlandLevels.file(guid, LEVEL).map(BeyondEditorLevels::seconds).orElse(0);
            result.setPublished(
                    _BeyondArchivePublished.newBuilder()
                            .setRules(rules(guid, level.version(), time))
                            .setVersion(level.version())
                            .setPublishTime((int) level.publishTime()));
        }
        return result.build();
    }

    private static boolean wasPublished(WonderlandLevel level) {
        return level.published() != null && !level.published().isEmpty();
    }

    /** A game keeps the file of a version, so the next one gets a new number. */
    private static int nextVersion(WonderlandLevel level) {
        return level.version() + (wasPublished(level) ? 1 : 0);
    }

    private static _BeyondLevelRules rules(long guid, int version, int time) {
        return _BeyondLevelRules.newBuilder()
                .setMaxPlayers(4)
                .setMinPlayers(1)
                .setShownVersion(99 + version)
                .setUploadTime(time)
                .setAllowCopy(BeyondLevelSystem.record(guid).isAllowCopy())
                .build();
    }

    private static int seconds(Path file) {
        try {
            return (int) Files.getLastModifiedTime(file).to(java.util.concurrent.TimeUnit.SECONDS);
        } catch (IOException e) {
            return 0;
        }
    }

    private static Path file(long guid, String ending) throws IOException {
        return WonderlandLevels.file(guid, ending)
                .orElseThrow(() -> new NoSuchFileException(guid + "." + ending));
    }
}
