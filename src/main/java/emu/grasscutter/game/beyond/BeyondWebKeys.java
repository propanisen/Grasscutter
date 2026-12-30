package emu.grasscutter.game.beyond;

import java.security.SecureRandom;
import java.util.*;

/** The keys the game shows on the pages of its level editor, so that they know the player. */
public final class BeyondWebKeys {
    /** The name under which the game asks for such a key. */
    public static final String APP = "ugc_login";

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Map<Integer, String> KEYS = new HashMap<>();

    private BeyondWebKeys() {}

    /** A player keeps the key until leaving the game: a page that is still open goes on working. */
    public static synchronized String of(int uid) {
        return KEYS.computeIfAbsent(
                uid,
                id -> {
                    var bytes = new byte[16];
                    RANDOM.nextBytes(bytes);
                    return HexFormat.of().formatHex(bytes);
                });
    }

    public static synchronized OptionalInt player(String key) {
        return KEYS.entrySet().stream()
                .filter(entry -> entry.getValue().equals(key))
                .mapToInt(Map.Entry::getKey)
                .findFirst();
    }

    public static synchronized void close(int uid) {
        KEYS.remove(uid);
    }
}
