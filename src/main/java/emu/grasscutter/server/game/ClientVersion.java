package emu.grasscutter.server.game;

import java.util.regex.Pattern;

/**
 * What a client says about itself when it logs in, e.g. {@code
 * OSRELWin7.3.0_R50108615_S49615968_D50111167}: its name and the numbers of its resources (R), its
 * silent data (S) and its data (D). A number it does not name is 0.
 */
public record ClientVersion(String name, int resources, int silenceData, int data) {
    /** The "Miliastra Sandbox" that the official launcher offers for this version of the game. */
    public static final String SANDBOX = "7.3.0.49816948";

    private static final Pattern NUMBER = Pattern.compile("_([RSD])(\\d{1,9})(?=_|$)");

    public static ClientVersion parse(String text) {
        if (text == null) text = "";
        int resources = 0, silenceData = 0, data = 0;
        for (var match = NUMBER.matcher(text); match.find(); ) {
            int number = Integer.parseInt(match.group(2));
            switch (match.group(1)) {
                case "R" -> resources = number;
                case "S" -> silenceData = number;
                default -> data = number;
            }
        }
        int end = text.indexOf('_');
        return new ClientVersion(end < 0 ? text : text.substring(0, end), resources, silenceData, data);
    }
}
