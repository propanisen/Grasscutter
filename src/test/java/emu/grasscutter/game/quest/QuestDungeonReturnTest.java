package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.enums.QuestState;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** The steps of Xiangling's domain: 1100401 enters it, 1100402 is the first that rolls back. */
@ExtendWith(ServerResourceFixture.class)
class QuestDungeonReturnTest {
    private static final Gson GSON = new Gson();
    private static final String ROLLBACK =
            """
            "failCond":[{"type":"QUEST_CONTENT_FAIL_DUNGEON","param":[1010,0]}],
            "failExec":[{"type":"QUEST_EXEC_ROLLBACK_QUEST","param":["1100401"]}]""";
    private static final String NO_ROLLBACK = "\"failCond\":[],\"failExec\":[]";

    private GameMainQuest main;
    private GameQuest enter;
    private GameQuest hidden;
    private GameQuest guarded;

    @BeforeEach
    void setup() {
        main = new GameMainQuest();
        main.setOwner(new Player());
        enter = step(1100401, 1, "QUEST_CONTENT_ENTER_DUNGEON", 1010, NO_ROLLBACK);
        hidden = step(1100499, 2, "QUEST_CONTENT_LUA_NOTIFY", 0, NO_ROLLBACK);
        guarded = step(1100402, 4, "QUEST_CONTENT_LUA_NOTIFY", 0, ROLLBACK);
        enter.setState(QuestState.QUEST_STATE_FINISHED);
        hidden.setState(QuestState.QUEST_STATE_UNFINISHED);
        guarded.setState(QuestState.QUEST_STATE_UNSTARTED);
    }

    private GameQuest find() {
        return QuestDungeonReturn.enteringStepToRepeat(List.of(enter, hidden, guarded));
    }

    @Test
    void leavingDuringTheHiddenStepRepeatsEntering() {
        assertSame(enter, find());
    }

    @Test
    void aStepThatRollsBackItselfIsLeftAlone() {
        hidden.setState(QuestState.QUEST_STATE_FINISHED);
        guarded.setState(QuestState.QUEST_STATE_UNFINISHED);
        assertNull(find());
    }

    @Test
    void nothingIsRepeatedBeforeEnteringOrAfterTheDomain() {
        enter.setState(QuestState.QUEST_STATE_UNFINISHED);
        hidden.setState(QuestState.QUEST_STATE_UNSTARTED);
        assertNull(find());

        enter.setState(QuestState.QUEST_STATE_FINISHED);
        hidden.setState(QuestState.QUEST_STATE_UNFINISHED);
        guarded.setState(QuestState.QUEST_STATE_FINISHED);
        assertNull(find());
    }

    @Test
    void anotherDomainOrAStepDoneByLeavingDoesNotCount() {
        var other = step(1100401, 1, "QUEST_CONTENT_ENTER_DUNGEON", 1011, NO_ROLLBACK);
        other.setState(QuestState.QUEST_STATE_FINISHED);
        assertNull(QuestDungeonReturn.enteringStepToRepeat(List.of(other, hidden, guarded)));

        var leaving = step(1100499, 2, "QUEST_CONTENT_LEAVE_SCENE", 20005, NO_ROLLBACK);
        leaving.setState(QuestState.QUEST_STATE_UNFINISHED);
        assertNull(QuestDungeonReturn.enteringStepToRepeat(List.of(enter, leaving, guarded)));
    }

    private GameQuest step(int id, int order, String finish, int param, String fail) {
        var data =
                GSON.fromJson(
                        """
                        {"subId":%d,"mainId":11004,"order":%d,"isRewind":%s,"acceptCond":[],
                         "finishCond":[{"type":"%s","param":[%d,0]}],%s}
                        """
                                .formatted(id, order, order == 1, finish, param, fail),
                        QuestData.class);
        return new GameQuest(main, data);
    }
}
