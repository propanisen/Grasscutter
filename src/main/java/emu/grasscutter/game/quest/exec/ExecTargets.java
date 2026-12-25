package emu.grasscutter.game.quest.exec;

import java.util.Arrays;

/** Reads a quest action parameter that names one target or several, as in "133509255,133509180". */
final class ExecTargets {
    private ExecTargets() {}

    /** The numbers of the parameter; empty if one of them is not a number. */
    static int[] parse(String param) {
        if (param == null) return new int[0];
        try {
            return Arrays.stream(param.split(","))
                    .map(String::trim)
                    .mapToInt(Integer::parseInt)
                    .toArray();
        } catch (NumberFormatException e) {
            return new int[0];
        }
    }
}
