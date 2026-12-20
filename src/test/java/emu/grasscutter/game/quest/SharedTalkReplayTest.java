package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.enums.QuestState;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * In "A Teapot to Call Home: Part I", step 1100808 waits for talk 1100815, which already finished
 * step 1100815 one step earlier. The talk is never offered again, so it has to count for 1100808.
 */
@ExtendWith(ServerResourceFixture.class)
class SharedTalkReplayTest {
    private static final Gson GSON = new Gson();

    @Test
    void aTalkThatFinishedAnEarlierStepOfTheQuestCountsForTheNextStep() throws Exception {
        var main = main(Set.of(1100815));
        step(main, 1100815, 1100815, QuestState.QUEST_STATE_FINISHED);
        var waiting = step(main, 1100808, 1100815, QuestState.QUEST_STATE_UNFINISHED);

        assertEquals(
                1100815,
                QuestManager.sharedTalkAlreadyDone(waiting, waiting.getQuestData().getFinishCond().get(0)));
    }

    @Test
    void aTalkDoneWithoutAnEarlierStepWaitingForItDoesNotCount() throws Exception {
        var main = main(Set.of(1100815));
        var waiting = step(main, 1100808, 1100815, QuestState.QUEST_STATE_UNFINISHED);
        step(main, 1100815, 1100899, QuestState.QUEST_STATE_FINISHED);

        assertEquals(
                0,
                QuestManager.sharedTalkAlreadyDone(waiting, waiting.getQuestData().getFinishCond().get(0)));
    }

    @Test
    void aTalkNotDoneYetDoesNotCount() throws Exception {
        var main = main(Set.of());
        var waiting = step(main, 1100808, 1100815, QuestState.QUEST_STATE_UNFINISHED);
        step(main, 1100815, 1100815, QuestState.QUEST_STATE_FINISHED);

        assertEquals(
                0,
                QuestManager.sharedTalkAlreadyDone(waiting, waiting.getQuestData().getFinishCond().get(0)));
    }

    private static GameMainQuest main(Set<Integer> doneTalks) throws ReflectiveOperationException {
        var main = new GameMainQuest();
        var steps = GameMainQuest.class.getDeclaredField("childQuests");
        steps.setAccessible(true);
        steps.set(main, new HashMap<Integer, GameQuest>());
        var talks = GameMainQuest.class.getDeclaredField("talks");
        talks.setAccessible(true);
        var map = new HashMap<Integer, Object>();
        for (int id : doneTalks) map.put(id, null);
        talks.set(main, map);
        main.setOwner(new Player());
        return main;
    }

    @SuppressWarnings("unchecked")
    private static GameQuest step(GameMainQuest main, int id, int talk, QuestState state)
            throws ReflectiveOperationException {
        var data =
                GSON.fromJson(
                        """
                        {"subId":%d,"mainId":11008,"failCond":[],"acceptCond":[],"finishCond":[
                          {"type":"QUEST_CONTENT_COMPLETE_TALK","param":[%d,0]}]}
                        """
                                .formatted(id, talk),
                        QuestData.class);
        var quest = new GameQuest(main, data);
        quest.setState(state);
        var steps = GameMainQuest.class.getDeclaredField("childQuests");
        steps.setAccessible(true);
        ((Map<Integer, GameQuest>) steps.get(main)).put(id, quest);
        return quest;
    }
}
