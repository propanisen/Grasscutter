package emu.grasscutter.game.beyond;

import com.google.protobuf.InvalidProtocolBufferException;
import emu.grasscutter.game.beyond.BeyondEditorFiles.Kind;
import emu.grasscutter.net.proto.BeyondLevel.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** The levels of test plays in the editor. */
public final class BeyondEditorTrial {
    /** The numbers of test plays: this one plus the id of the player. */
    private static final long FIRST_GUID = 1_150_000_000_000_000_000L;

    /** 2026-01-01, so that the numbers of the versions stay small. */
    private static final long FIRST_SECOND = 1_767_225_600L;

    /** The version of the last test play of each player. */
    private static final Map<Integer, Integer> VERSIONS = new ConcurrentHashMap<>();

    /** The game puts the player on the ground of the empty scene of the editor. */
    static final WonderlandLevel.Point START =
            new WonderlandLevel.Point(new float[] {0, 0.5f, 0}, new float[3], 0);

    static final int FALL_HEIGHT = -100;

    private BeyondEditorTrial() {}

    /**
     * The game uploads the same kind of file it plays from; only the number of the level is missing.
     * False when the file has not arrived or cannot be read.
     */
    static boolean prepare(int uid) {
        var file =
                BeyondEditorFiles.file(uid, Kind.TRIAL)
                        .flatMap(bytes -> numbered(bytes, guid(uid), nextVersion(uid)));
        return file.isPresent()
                && BeyondEditorFiles.store(BeyondEditorFiles.key(uid, Kind.TRIAL), file.get());
    }

    /** A file of the editor with the number of its level, or nothing when it is no level. */
    static Optional<byte[]> numbered(byte[] file, long guid, int version) {
        try {
            var level = _BeyondLevelPlayFile.parseFrom(file).toBuilder();
            return Optional.of(level.setGuid(guid).setVersion(version).build().toByteArray());
        } catch (InvalidProtocolBufferException e) {
            return Optional.empty();
        }
    }

    /** The game keeps the file of a version on the disk, so the next test play gets a new number. */
    private static int nextVersion(int uid) {
        int now = (int) (System.currentTimeMillis() / 1000 - FIRST_SECOND);
        return VERSIONS.merge(uid, now, (before, next) -> Math.max(before + 1, next));
    }

    /** Where the game of the player finds the file of this level. */
    public static Optional<_BeyondLevelFileRsp.Builder> file(int uid, long guid) {
        if (guid != guid(uid)) return Optional.empty();
        var key = BeyondEditorFiles.key(uid, Kind.TRIAL);
        return BeyondEditorFiles.file(key)
                .map(
                        file ->
                                _BeyondLevelFileRsp.newBuilder()
                                        .setGuid(guid)
                                        .setVersion(level(uid).version())
                                        .setUrl(BeyondEditorFiles.url(key))
                                        .setSize(file.length));
    }

    static boolean isTrial(long guid) {
        return guid >= FIRST_GUID && guid <= FIRST_GUID + 0xffffffffL;
    }

    private static long guid(int uid) {
        return FIRST_GUID + Integer.toUnsignedLong(uid);
    }

    /** Everything in it comes from the file, the server adds nothing. */
    static WonderlandLevel level(int uid) {
        return new WonderlandLevel(
                guid(uid),
                VERSIONS.getOrDefault(uid, 1),
                "Test play",
                null,
                null,
                null,
                null,
                null,
                null,
                START,
                FALL_HEIGHT,
                List.of(),
                null,
                null,
                null,
                null,
                0,
                false,
                false,
                true);
    }
}
