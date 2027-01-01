package emu.grasscutter.game.city;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import emu.grasscutter.data.excels.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class WeeklyStoriesTest {
    private static final Gson GSON = new Gson();

    private static final WeeklyStories.Plan MOON =
            WeeklyStories.selenic(
                    GSON.fromJson(
                            "[{\"KFJIECOPANP\":2,\"LHDCECFAPHG\":[117],\"GAPONIMLKCL\":601701},"
                                    + "{\"KFJIECOPANP\":1,\"rewardId\":7,\"LHDCECFAPHG\":[101,102]}]",
                            new TypeToken<List<FlowerLandReputationTaskGroupData>>() {}.getType()),
                    GSON.fromJson(
                            "[{\"NIJIFPIDGHC\":102,\"parentQuestIdList\":[2]},"
                                    + "{\"NIJIFPIDGHC\":101,\"parentQuestIdList\":[1]},"
                                    + "{\"NIJIFPIDGHC\":117,\"parentQuestIdList\":[17]},"
                                    + "{\"NIJIFPIDGHC\":113,\"preQuestIdList\":[2],\"GIHIAKBCDNC\":["
                                    + "{\"param\":[\"50,3\"],\"type\":\"BATCH_AND_QUEST_GLOBAL_VAR_LESS\"},"
                                    + "{\"param\":[\"60,1;61,1\"],\"type\":\"BATCH_AND_QUEST_GLOBAL_VAR_EQUAL\"}]},"
                                    + "{\"NIJIFPIDGHC\":114,\"GIHIAKBCDNC\":[{\"param\":[\"\"]}]}]",
                            new TypeToken<List<FlowerLandReputationTaskData>>() {}.getType()));

    private static int next(Set<Integer> finished, boolean open, Map<Integer, Long> repeated) {
        var task =
                WeeklyStories.next(
                        MOON,
                        t -> finished.contains(t.id()),
                        p -> p.needVariable() == 0 || open,
                        needs -> true,
                        repeated);
        return task == null ? 0 : task.id();
    }

    @Test
    void thePartsComeInOrderAndRepeatsFillTheGaps() {
        assertEquals(101, next(Set.of(), true, Map.of()));
        assertEquals(102, next(Set.of(101), true, Map.of()));
        assertEquals(117, next(Set.of(101, 102), true, Map.of()));
        assertEquals(113, next(Set.of(101, 102), false, Map.of()));
        assertEquals(114, next(Set.of(101, 102), false, Map.of(113, 5L)));
        assertEquals(113, next(Set.of(101, 102, 117), true, Map.of(113, 5L, 114, 6L)));
    }

    @Test
    void aRepeatableQuestNeedsAllItsVariables() {
        var needs = MOON.repeats().get(0).needs();
        var variables = new HashMap<>(Map.of(50, 2, 60, 1, 61, 1));
        assertTrue(needs.areMet(id -> id == 2, id -> variables.getOrDefault(id, 0)));
        assertFalse(needs.areMet(id -> false, id -> variables.getOrDefault(id, 0)));
        variables.put(50, 3);
        assertFalse(needs.areMet(id -> true, id -> variables.getOrDefault(id, 0)));
        variables.putAll(Map.of(50, 0, 61, 0));
        assertFalse(needs.areMet(id -> true, id -> variables.getOrDefault(id, 0)));
        assertEquals(List.of(), MOON.repeats().get(1).needs().variables());
    }

    @Test
    void questsNoStageNamesBelongToTheNextOne() {
        var plan =
                WeeklyStories.tsarist(
                        GSON.fromJson(
                                "[{\"stageId\":1,\"LHDCECFAPHG\":[101]},{\"stageId\":2},{\"stageId\":3}]",
                                new TypeToken<List<ReputationSnezStageData>>() {}.getType()),
                        GSON.fromJson(
                                "[{\"NIJIFPIDGHC\":107,\"startQuestId\":7768101},"
                                        + "{\"NIJIFPIDGHC\":101,\"startQuestId\":7766401}]",
                                new TypeToken<List<ReputationSnezQuestData>>() {}.getType()));
        assertEquals(2, plan.parts().size());
        assertEquals(List.of(77681), plan.parts().get(1).tasks().get(0).mainQuests());
        assertEquals(2, WeeklyStories.partOf(plan, plan.parts().get(1).tasks().get(0)));
    }

    @Test
    void onlyAHiddenQuestLeavesTheWeekFree() {
        var quests = emu.grasscutter.data.GameData.getMainQuestDataMap();
        for (var row : List.of("{\"id\":990001,\"showType\":\"QUEST_HIDDEN\"}", "{\"id\":990002}")) {
            var quest = GSON.fromJson(row, emu.grasscutter.data.binout.MainQuestData.class);
            quests.put(quest.getId(), quest);
        }
        try {
            assertTrue(WeeklyStories.isHidden(task(990001)));
            assertFalse(WeeklyStories.isHidden(task(990002)));
            assertFalse(WeeklyStories.isHidden(task(990003)));
        } finally {
            quests.remove(990001);
            quests.remove(990002);
        }
    }

    private static WeeklyStories.Task task(int mainQuest) {
        return new WeeklyStories.Task(1, 1, List.of(mainQuest), WeeklyStories.Needs.NONE);
    }
}
