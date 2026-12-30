package emu.grasscutter.game.beyond;

import java.security.SecureRandom;
import java.util.*;

/**
 * The files the level editor sends. It first asks where to send them, uploads them over HTTP and
 * then says that it is done. Until then they are only kept here, like a file the player loads.
 */
public final class BeyondEditorFiles {
    /** The largest file the server takes. */
    public static final int MAX_SIZE = 64 << 20;

    /** What a file is for. A player has one of each at a time. */
    public enum Kind {
        TRIAL,
        LEVEL,
        PROJECT,
        DOWNLOAD
    }

    private static final SecureRandom RANDOM = new SecureRandom();

    /** The files lie under keys only their player gets to know. */
    private static final Map<Integer, Map<Kind, String>> KEYS = new HashMap<>();

    private static final Map<String, byte[]> FILES = new HashMap<>();

    private BeyondEditorFiles() {}

    /** The address for the next upload of the player. The file before is thrown away. */
    public static synchronized String open(int uid, Kind kind) {
        var bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        var key = HexFormat.of().formatHex(bytes);
        var before = KEYS.computeIfAbsent(uid, id -> new EnumMap<>(Kind.class)).put(kind, key);
        FILES.remove(before);
        FILES.put(key, new byte[0]);
        return url(key);
    }

    /** The address from which the player can load this file. */
    public static synchronized String offer(int uid, byte[] file) {
        var url = open(uid, Kind.DOWNLOAD);
        store(key(uid, Kind.DOWNLOAD), file);
        return url;
    }

    /** The part of the address the game puts behind the one of the service. */
    static String url(String key) {
        return "/upload/" + key;
    }

    /** False when nobody has been given this key. */
    public static synchronized boolean store(String key, byte[] file) {
        return FILES.computeIfPresent(key, (same, before) -> file) != null;
    }

    public static synchronized Optional<byte[]> file(String key) {
        return Optional.ofNullable(FILES.get(key)).filter(file -> file.length > 0);
    }

    static Optional<byte[]> file(int uid, Kind kind) {
        return file(key(uid, kind));
    }

    static synchronized String key(int uid, Kind kind) {
        return KEYS.getOrDefault(uid, Map.of()).getOrDefault(kind, "");
    }

    /** Called when the player leaves the game. */
    public static synchronized void close(int uid) {
        var keys = KEYS.remove(uid);
        if (keys != null) FILES.keySet().removeAll(keys.values());
    }
}
