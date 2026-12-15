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
 * "Kaeya's Problem" was saved with 46104 unstarted although its corrected start condition, 46109
 * finished, already held. Logging in checks such steps again.
 */
@ExtendWith(ServerResourceFixture.class)
class RecheckWaitingStepsTest {
    private static final Gson GSON = new Gson();

    @Test
    void unstartedStepsAskForTheStepsTheyWaitFor() throws ReflectiveOperationException {
        var player = new Player();
        var main = new GameMainQuest();
        var field = GameMainQuest.class.getDeclaredField("childQuests");
        field.setAccessible(true);
        var steps = new HashMap<Integer, GameQuest>();
        field.set(main, steps);
        main.setOwner(player);

        steps.put(46104, step(main, 46104, 46109, QuestState.QUEST_STATE_UNSTARTED));
        steps.put(46105, step(main, 46105, 46109, QuestState.QUEST_STATE_UNSTARTED));
        steps.put(46103, step(main, 46103, 46108, QuestState.QUEST_STATE_UNFINISHED));

        var waits = QuestManager.waitedForSteps(List.of(main));

        // Once per step waited for, and not for steps that already run.
        assertEquals(1, waits.size());
        assertArrayEquals(new int[] {46109, 3}, waits.get(0));
    }

    private static GameQuest step(GameMainQuest main, int id, int after, QuestState state) {
        var data =
                GSON.fromJson(
                        """
                        {"subId":%d,"mainId":461,"finishCond":[],"failCond":[],"acceptCond":[
                          {"type":"QUEST_COND_STATE_EQUAL","param":[%d,3]}]}
                        """
                                .formatted(id, after),
                        QuestData.class);
        var quest = new GameQuest(main, data);
        quest.setState(state);
        return quest;
    }
}
