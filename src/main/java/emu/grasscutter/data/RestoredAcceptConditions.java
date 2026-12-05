package emu.grasscutter.data;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.data.excels.quest.QuestData.QuestAcceptCondition;
import emu.grasscutter.game.quest.enums.LogicType;
import emu.grasscutter.utils.FileUtils;
import emu.grasscutter.utils.JsonUtils;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Puts back start conditions of quest steps that were lost in the 7.x data.
 *
 * <p>In the 7.x data many steps in the middle of a quest start when "quest 0 is finished", the
 * placeholder left where a prerequisite was lost; such a step never starts and its quest stops
 * there. Ayaka's Story Quest stopped this way after "Go to the scene of the incident", and Inazuma
 * Act II waits for it.
 *
 * <p>{@code /quests/restored_accept_conditions.json} holds the conditions of these steps from the
 * game 3.7 data, where they were still intact. It lists only steps that wait for quest 0 in 7.2,
 * that existed in the same main quest in 3.7, whose 3.7 condition names steps that still exist and,
 * in the same main quest, come earlier, and whose condition types the server knows.
 *
 * <p>{@code /quests/restored_accept_conditions_5_0.json} does the same from the game 5.0 data,
 * which still had many conditions lost by 7.2: steps that wait for quest 0 in 7.2 and that the 3.7
 * table does not cover, that existed in the same main quest in 5.0 with a real condition, whose
 * condition types the server knows and whose named steps still exist. Among them are the openings
 * of the Serenitea Pot and of the Chasm quests that Interlude Act III waits for, and most of the
 * Archon Quests from Sumeru on. Step 300012, the opening of Sumeru, is newer than 5.0: it was put
 * in front of 300011 and takes over the condition 300011 had in 5.0.
 *
 * <p>{@code /quests/restored_accept_conditions_6_5.json} adds the steps that the quest table of the
 * "6.5.0 GC" resource pack (guyuqaq/LunaGC-Resources) still has with a real condition and that the
 * other two tables do not cover, under the same rules as the 5.0 table.
 *
 * <p>The 3.7 table is applied first. A condition is replaced only while it is still the quest 0
 * placeholder, so newer data that fixes a step wins.
 */
public final class RestoredAcceptConditions {
    static final String RESOURCE = "/quests/restored_accept_conditions.json";
    static final String RESOURCE_5_0 = "/quests/restored_accept_conditions_5_0.json";
    static final String RESOURCE_6_5 = "/quests/restored_accept_conditions_6_5.json";

    private RestoredAcceptConditions() {}

    /** Applies the table to the loaded quest data; returns how many steps were restored. */
    public static int apply() {
        return apply(read(RESOURCE)) + apply(read(RESOURCE_5_0)) + apply(read(RESOURCE_6_5));
    }

    static List<Entry> read(String resource) {
        try {
            var raw = new String(FileUtils.readResource(resource), StandardCharsets.UTF_8);
            return JsonUtils.loadToList(new StringReader(raw), Entry.class);
        } catch (Exception e) {
            Grasscutter.getLogger()
                    .error("Could not read the restored quest start conditions in " + resource, e);
            return List.of();
        }
    }

    static int apply(List<Entry> entries) {
        int restored = 0;
        if (entries == null) return 0;
        for (var entry : entries) {
            QuestData quest = GameData.getQuestDataMap().get(entry.subId);
            if (quest != null
                    && quest.restoreAcceptConditions(entry.acceptCond, entry.acceptCondComb))
                restored++;
        }
        Grasscutter.getLogger().debug("Restored the start conditions of {} quest steps.", restored);
        return restored;
    }

    static final class Entry {
        int subId;
        LogicType acceptCondComb;
        List<QuestAcceptCondition> acceptCond;
    }
}
