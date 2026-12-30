package emu.grasscutter.game.gcg;

import com.google.protobuf.CodedInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;

/**
 * The client has no button that lets the server play the player's cards, so it gets one: a script
 * puts it on the table. Pressed, it asks for a deck with one of two numbers that no deck has.
 *
 * <p>The source is tools/card-game-button. Its names belong to the 7.3.0 client.
 */
public final class GcgAutoButton {
    public static final int ON = 7300001;
    public static final int OFF = 7300002;

    private static final byte[] GIVEN = "?????".getBytes(StandardCharsets.US_ASCII);

    /** By the number the client uses for its language. */
    private static final String[] LANGUAGES = {
        "", "en", "zh", "tw", "fr", "de", "es", "pt", "ru", "ja", "ko", "th", "vi", "id", "tr", "it"
    };

    private static byte[] script;

    private GcgAutoButton() {}

    /** The script for one player, with the state and the language written into it. */
    static synchronized byte[] script(boolean on, int language) {
        if (script == null) {
            try (var input = GcgAutoButton.class.getResourceAsStream("/lua/card_autoplay.luac")) {
                script = input.readAllBytes();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        var code = language > 0 && language < LANGUAGES.length ? LANGUAGES[language] : "en";
        var given = ((on ? "1" : "0") + code + "  ").getBytes(StandardCharsets.US_ASCII);
        var copy = script.clone();
        System.arraycopy(given, 0, copy, placeOf(copy), GIVEN.length);
        return copy;
    }

    private static int placeOf(byte[] bytes) {
        for (int i = 0; i + GIVEN.length <= bytes.length; i++) {
            if (Arrays.equals(bytes, i, i + GIVEN.length, GIVEN, 0, GIVEN.length)) return i;
        }
        throw new IllegalStateException("the script has no place for the state");
    }

    /** The language the client names when it logs in, or 0. */
    public static int languageOf(byte[] login) {
        try {
            var input = CodedInputStream.newInstance(login);
            for (int tag = input.readTag(); tag != 0; tag = input.readTag()) {
                if (tag == 11 << 3) return input.readUInt32();
                input.skipField(tag);
            }
        } catch (IOException ignored) {
            // the button is then in English
        }
        return 0;
    }

    /** The client's own name for its version, see {@code ClientVersion}. */
    public static String versionOf(byte[] login) {
        try {
            var input = CodedInputStream.newInstance(login);
            for (int tag = input.readTag(); tag != 0; tag = input.readTag()) {
                if (tag == (14 << 3 | 2)) return input.readString();
                input.skipField(tag);
            }
        } catch (IOException ignored) {
            // then the server's own region data has to do
        }
        return "";
    }

    /**
     * Whether a phone or tablet logs in. The script is compiled for the Windows client, so nobody
     * else may get it.
     */
    public static boolean isMobile(byte[] login) {
        try {
            var input = CodedInputStream.newInstance(login);
            for (int tag = input.readTag(); tag != 0; tag = input.readTag()) {
                if (tag == 6 << 3) {
                    // iOS, Android and their cloud versions
                    int platform = input.readUInt32();
                    if (platform == 1 || platform == 2) return true;
                    if (platform == 6 || platform == 7 || platform == 13) return true;
                } else if (tag == (4 << 3 | 2) || tag == (7 << 3 | 2) || tag == (14 << 3 | 2)) {
                    // the device, the platform and the version, e.g. OSRELAndroid7.3.0
                    var text = input.readString().toLowerCase(Locale.ROOT);
                    if (text.contains("android") || text.contains("iphone")) return true;
                    if (text.contains("ipad") || text.contains("relios")) return true;
                } else {
                    input.skipField(tag);
                }
            }
        } catch (IOException ignored) {
            return true;
        }
        return false;
    }
}
