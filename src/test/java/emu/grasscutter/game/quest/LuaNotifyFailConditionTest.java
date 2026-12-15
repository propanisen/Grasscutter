package emu.grasscutter.game.quest;

import static emu.grasscutter.game.quest.enums.QuestContent.QUEST_CONTENT_LUA_NOTIFY;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.player.Player;
import java.util.HashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Sumeru step 302231 follows 302209, which finishes on the script notice "220162002", and fails on
 * that same notice. The count kept for finishing still held it, so the next notice failed 302231.
 */
@ExtendWith(ServerResourceFixture.class)
class LuaNotifyFailConditionTest {
    private static final Gson GSON = new Gson();
    private static final String RESET = "220162002";

    private Player player;
    private GameQuest step;
    private QuestData stepData;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        player = new Player();
        var parent = new GameMainQuest();
        var field = GameMainQuest.class.getDeclaredField("childQuests");
        field.setAccessible(true);
        field.set(parent, new HashMap<Integer, GameQuest>());
        parent.setOwner(player);

        stepData =
                GSON.fromJson(
                        """
                        {"subId":302231,"mainId":3022,"finishCond":[],"failCond":[
                          {"type":"QUEST_CONTENT_LUA_NOTIFY","param_str":"%s"}]}
                        """
                                .formatted(RESET),
                        QuestData.class);
        step = new GameQuest(parent, stepData);
        // The notice that finished the step before.
        player.getPlayerProgress().addToCurrentProgress(RESET, 1);
    }

    @Test
    void earlierNoticeDoesNotFailTheStep() {
        assertFalse(fail(""));
        assertFalse(fail("2201620020"));
        assertArrayEquals(new int[] {0}, step.getFailProgressList());
    }

    @Test
    void noticeSentWhileTheStepRunsFailsIt() {
        player.getPlayerProgress().addToCurrentProgress(RESET, 1);
        assertTrue(fail(RESET));
        assertArrayEquals(new int[] {1}, step.getFailProgressList());
    }

    private boolean fail(String notice) {
        return GameMainQuest.updateContentProgress(
                new QuestSystem(null),
                step,
                stepData.getFailCond(),
                step.getFailProgressList(),
                true,
                QUEST_CONTENT_LUA_NOTIFY,
                notice);
    }
}
