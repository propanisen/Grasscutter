package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.utils.JsonUtils;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StepGivingsTest {
    private static QuestData step(int id, String extra) {
        return JsonUtils.decode(
                "{\"subId\":" + id + ",\"mainId\":76051,\"acceptCond\":[],\"failCond\":[]," + extra + "}",
                QuestData.class);
    }

    @Test
    void onlyHandInsNoActionOpensAreOpenedByTheirStep() {
        var waiting =
                step(
                        7605102,
                        "\"finishCond\":[{\"type\":\"QUEST_CONTENT_FINISH_ITEM_GIVING\",\"param\":[7605101,0]}]");
        var opener =
                step(
                        7605101,
                        "\"finishCond\":[],\"finishExec\":[{\"type\":\"QUEST_EXEC_ACTIVE_ITEM_GIVING\",\"param\":[\"7605101\"]}]");
        var closer =
                step(
                        7605103,
                        "\"finishCond\":[],\"finishExec\":[{\"type\":\"QUEST_EXEC_DEACTIVE_ITEM_GIVING\",\"param\":[\"7605101\"]}]");
        assertEquals(
                IntSet.of(7605101),
                StepGivings.missing(waiting, StepGivings.openedBy(List.of(waiting, closer))));
        assertTrue(
                StepGivings.missing(waiting, StepGivings.openedBy(List.of(waiting, opener)))
                        .isEmpty());
        assertTrue(StepGivings.missing(opener, IntSet.of()).isEmpty());
    }

    @Test
    void itemsNothingGivesAreNeededUntilTheyAreHandedOver(@TempDir Path folder) throws Exception {
        var file = folder.resolve("items.json");
        Files.writeString(
                file,
                "[{\"givingId\":7768106,\"items\":{\"121732\":1,\"121733\":2}},{\"givingId\":5,\"items\":{\"9\":1}}]");
        var lost = StepGivings.readLostItems(file);
        var step =
                step(
                        7768106,
                        "\"finishCond\":[{\"type\":\"QUEST_CONTENT_COMPLETE_TALK\",\"param\":[5,0]},"
                                + "{\"type\":\"QUEST_CONTENT_FINISH_ITEM_GIVING\",\"param\":[7768106,0]}]");
        assertEquals(Map.of(121732, 1, 121733, 2), StepGivings.needed(step, new int[2], lost));
        assertTrue(StepGivings.needed(step, new int[] {0, 1}, lost).isEmpty());
        assertTrue(StepGivings.readLostItems(folder.resolve("missing.json")).isEmpty());
    }
}
