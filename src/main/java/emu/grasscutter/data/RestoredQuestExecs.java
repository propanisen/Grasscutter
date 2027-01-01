package emu.grasscutter.data;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.excels.quest.QuestData.QuestExecParam;
import emu.grasscutter.utils.FileUtils;
import emu.grasscutter.utils.JsonUtils;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Puts back the actions of quest steps that the 7.2 data lost.
 *
 * <p>In the 7.2 data thousands of steps have no actions for when they start, finish or fail, while
 * the quest table of the "6.5.0 GC" resource pack (guyuqaq/LunaGC-Resources) still has them. These
 * actions spawn the chests, monsters and NPCs a step needs. In Kaeya's Story Quest, step 46204
 * waits for an item from a chest that its start action puts in Mondstadt; without it there was no
 * chest and the quest could not go on.
 *
 * <p>{@code /quests/restored_execs_6_5.json} lists, for steps in the same main quest in both data
 * sets, the 6.5 actions of every list that is empty in 7.2, both in the quest table and in the
 * per-quest data. A list is only taken whole, when the server runs every action in it and every
 * scene group it names exists. A list that the 7.2 data fills is never changed.
 */
public final class RestoredQuestExecs {
    static final String RESOURCE = "/quests/restored_execs_6_5.json";

    /**
     * Actions that no data set has but the scripts show. Caribert 800921 waits for "13330272801",
     * which only the script of the dynamic group 133302728 sends; nothing loads that group, and
     * 800918 drops it again, so 800921 loads it.
     *
     * <p>Nod-Krai Act VI enters the night version of Nasha Town (dungeon 1282) through the entry
     * at point 1814, which the data only locks again at the end (602705). Without the unlock the
     * entry never showed and "Go to Nasha Town" could not finish, so 602701 unlocks it.
     *
     * <p>The character quests of "Witch's Revelation" (74692 to 74698) go into their story scene
     * from a talk at the fortune-teller's stall. Point 2108 next to it is the entry to Diona's only;
     * it is open while her quest leads there and closes once the fight is won. The objects of the
     * stall are in group 133401845, which only 74717 names, after the last of the seven quests; the
     * quests at the stall load it.
     *
     * <p>"Witch's Homework" the same way: 1000404 (Mona) and 7009204 open the entries the end of the
     * quest closes, 1000501 (Albedo) and 1000704 (Venti) load the group the quest drops.
     * 1000706 takes trial Venti (168) away when it ends or fails, so it also hands him out. Its group
     * comes from the scripts table, but one list has to be in one table. 7615901
     * (Nicole) shows the floating island 7615902 hides again, 7615905 opens the entry to her room with a stand-in door
     * and 7615907 puts the chest there. Mona's and Nicole's are tested.
     *
     * <p>Irminsul (dungeon 1311) is crossed and the first fight there is fought with the Traveler
     * and the Wanderer, who flies over the gaps; the data hands them out only from 603605 on.
     */
    static final String MANUAL = "/quests/restored_execs_manual.json";

    /**
     * Steps whose enemies or objects sit in a group that nothing loads. No data set has their start
     * actions, but the script of exactly one group reports the step as done, and the same quest
     * drops that group later. Made by {@code tools/quest-group-derive.py}.
     */
    static final String FROM_SCRIPTS = "/quests/restored_execs_scripts.json";

    private RestoredQuestExecs() {}

    /** Applies the table to the loaded quest data; returns how many lists were restored. */
    public static int apply() {
        int restored =
                apply(read(RESOURCE))
                        + apply(read(MANUAL))
                        + apply(read(FROM_SCRIPTS))
                        + apply(RestoredAcceptConditions.readPack(
                                RestoredAcceptConditions.NEW_QUESTS, Entry.class));
        Grasscutter.getLogger().debug("Restored actions of {} quest step lists.", restored);
        return restored;
    }

    static int apply(List<Entry> entries) {
        int restored = 0;
        for (var entry : entries) {
            var quest = GameData.getQuestDataMap().get(entry.subId);
            if (quest == null) continue;
            restored += quest.restoreExecs(entry.beginExec, entry.finishExec, entry.failExec);
        }
        return restored;
    }

    static List<Entry> read(String resource) {
        try {
            var raw = new String(FileUtils.readResource(resource), StandardCharsets.UTF_8);
            return JsonUtils.loadToList(new StringReader(raw), Entry.class);
        } catch (Exception e) {
            Grasscutter.getLogger()
                    .error("Could not read the restored quest actions in " + resource, e);
            return List.of();
        }
    }

    static final class Entry {
        int subId;
        List<QuestExecParam> beginExec;
        List<QuestExecParam> finishExec;
        List<QuestExecParam> failExec;
    }
}
