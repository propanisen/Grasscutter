package emu.grasscutter.game.quest;

import static emu.grasscutter.game.quest.enums.QuestContent.QUEST_CONTENT_QUEST_STATE_EQUAL;
import static emu.grasscutter.game.quest.enums.QuestState.*;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.player.Player;
import java.util.HashMap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Ayaka's Story Quest step 1200505 starts after 1200503 has finished and fails "when 1200503 is
 * finished". Read as a live state, it failed the moment it started and the chapter could not go on.
 */
@ExtendWith(ServerResourceFixture.class)
class QuestStateFailConditionTest {
    private static final Gson GSON = new Gson();
    private static final int MAIN = 12005;
    private static final int EARLIER = 1200503;
    private static final int STEP = 1200505;

    private QuestData previousEarlier;
    private GameQuest earlier;
    private GameQuest step;
    private QuestData stepData;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        var player = new Player();
        var parent = new GameMainQuest();
        set(parent, "ownerUid", player.getUid());
        set(parent, "parentQuestId", MAIN);
        set(parent, "childQuests", new HashMap<Integer, GameQuest>());
        parent.setOwner(player);
        player.getQuestManager().getMainQuests().put(MAIN, parent);

        var earlierData =
                GSON.fromJson(
                        "{subId:%d,mainId:%d,finishCond:[],failCond:[]}".formatted(EARLIER, MAIN),
                        QuestData.class);
        previousEarlier = GameData.getQuestDataMap().put(EARLIER, earlierData);
        earlier = new GameQuest(parent, earlierData);
        parent.getChildQuests().put(EARLIER, earlier);
        earlier.setState(QUEST_STATE_FINISHED); // Finished before the step starts.

        stepData =
                GSON.fromJson(
                        """
                        {"subId":%d,"mainId":%d,"finishCond":[],"failCond":[
                          {"type":"QUEST_CONTENT_QUEST_STATE_EQUAL","param":[%d,3]}]}
                        """
                                .formatted(STEP, MAIN, EARLIER),
                        QuestData.class);
        step = new GameQuest(parent, stepData);
        parent.getChildQuests().put(STEP, step);
    }

    @AfterEach
    void restore() {
        if (previousEarlier == null) GameData.getQuestDataMap().remove(EARLIER);
        else GameData.getQuestDataMap().put(EARLIER, previousEarlier);
    }

    @Test
    void questFinishedBeforeTheStepStartedDoesNotFailIt() {
        // The recheck when a step starts carries no event parameters.
        assertFalse(fail());
        // Another quest changing state is no reason either.
        assertFalse(fail(1200504, 3));
        assertArrayEquals(new int[] {0}, step.getFailProgressList());
    }

    @Test
    void questReachingTheStateWhileTheStepRunsFailsIt() {
        earlier.setState(QUEST_STATE_UNFINISHED);
        assertFalse(fail(EARLIER, 2));
        earlier.setState(QUEST_STATE_FINISHED);
        assertTrue(fail(EARLIER, 3));
        assertArrayEquals(new int[] {1}, step.getFailProgressList());
    }

    private boolean fail(int... params) {
        return GameMainQuest.updateContentProgress(
                new QuestSystem(null),
                step,
                stepData.getFailCond(),
                step.getFailProgressList(),
                true,
                QUEST_CONTENT_QUEST_STATE_EQUAL,
                "",
                params);
    }

    private static void set(GameMainQuest parent, String name, Object value)
            throws ReflectiveOperationException {
        var field = GameMainQuest.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(parent, value);
    }
}
