package emu.grasscutter.game.entity.gadget.chest;

/**
 * The drop of a chest or search point whose script names none.
 *
 * <p>The scripts of the newer regions lack drop IDs and tags. The native tables hold one entry per
 * kind and region, so the entry the older regions use for the same kind stands in.
 */
public final class DefaultInteractDrops {
    // Keys of ChestDrop.json, which are Chinese. They are identifiers, not text to translate.
    private static final String MORA_BOX = "\u6469\u62c9\u77f3\u7bb1";
    private static final String SEARCH = "\u641c\u522e\u70b9\u89e3\u8c1c\u901a\u7528";
    private static final String SEARCH_WATER = "\u6c34\u4e0a\u641c\u522e\u70b9";
    private static final String SEARCH_CLIFF =
            "\u4e00\u6b21\u6027\u641c\u522e\u70b9\u5ced\u58c1";

    private DefaultInteractDrops() {}

    /** The box that gives Mora: "Crude", "Junk" and the chest models that name no grade. */
    public static boolean isBox(String jsonName) {
        return jsonName != null
                && !jsonName.contains("SearchPoint")
                && (jsonName.contains("Chest") || jsonName.contains("TreasureBox"));
    }

    static String moraBoxTag(int cityId) {
        return MORA_BOX + region(cityId);
    }

    static String tag(String jsonName, int cityId) {
        String kind = SEARCH;
        if (isBox(jsonName)) {
            kind = MORA_BOX;
        } else if (jsonName != null
                && (jsonName.contains("OnWater") || jsonName.contains("SearchPoint_UW"))) {
            kind = SEARCH_WATER;
        } else if ("SearchPoint_Rock".equals(jsonName)) {
            kind = SEARCH_CLIFF;
        }
        return kind + region(cityId);
    }

    /** The tables end with Snezhnaya, which also covers Nod-Krai (7). */
    private static String region(int cityId) {
        return switch (cityId) {
            case 2 -> "\u7483\u6708";
            case 3 -> "\u7a3b\u59bb";
            case 4 -> "\u987b\u5f25";
            case 5 -> "\u67ab\u4e39";
            case 6 -> "\u7eb3\u5854";
            case 7, 8, 9 -> "\u81f3\u51ac";
            default -> "\u8499\u5fb7";
        };
    }

    /**
     * The region a group of the open world belongs to. The scripts of the newer regions have no
     * area, but the group number starts with the region.
     */
    static String regionOfGroup(int sceneId, int groupId) {
        if (sceneId != 3) return null;
        return switch (groupId / 100000) {
            case 1330 -> "mondstadt";
            case 1331 -> "liyue";
            case 1332 -> "inazuma";
            case 1333 -> "sumeru";
            case 1334 -> "fontaine";
            case 1335 -> "natlan";
            case 1336 -> "nodkrai";
            case 1337 -> "snezhnaya";
            default -> null;
        };
    }
}
