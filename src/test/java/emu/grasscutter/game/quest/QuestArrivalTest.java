package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.enums.QuestState;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** The steps 703422 and 703414: the second talk in scene 20395 is far from where the room starts. */
@ExtendWith(ServerResourceFixture.class)
class QuestArrivalTest {
    private static final String PLACE = "[20395_4:9508.011,381.772,6731.766,0.000,307.476,0.000]";

    private final GameMainQuest main = new GameMainQuest();

    private GameQuest step(int id, int order, QuestState state, String finish, int guideScene, String place) {
        main.setOwner(new Player());
        var data =
                new Gson()
                        .fromJson(
                                """
                                {"subId":%d,"mainId":7034,"order":%d,"acceptCond":[],"failCond":[],
                                 "finishCond":[%s],"guide":{"guideScene":%d,"param":["%s"]}}
                                """
                                        .formatted(id, order, finish, guideScene, place),
                                QuestData.class);
        var quest = new GameQuest(main, data);
        quest.setState(state);
        return quest;
    }

    private GameQuest entering(QuestState state) {
        return step(703422, 1, state,
                "{\"type\":\"QUEST_CONTENT_PRESENT_AT_SPECIFIC_SCENE\",\"param\":[20395,0]}", 1162,
                "[1162_321:-0.146,0.451,138.928]");
    }

    @Test
    void theRoomIsEnteredWhereTheNextTalkWaits() {
        var talk = step(703414, 2, QuestState.QUEST_STATE_UNSTARTED, "", 20395, PLACE);
        var place =
                QuestArrival.placeIn(
                        List.of(talk, entering(QuestState.QUEST_STATE_UNFINISHED)), 20395);
        assertNotNull(place);
        assertEquals(9508.011f, place.getX(), 0.01f);
        assertEquals(6731.766f, place.getZ(), 0.01f);
    }

    @Test
    void aRunningTalkInTheRoomIsFoundAgain() {
        var talk = step(703414, 2, QuestState.QUEST_STATE_UNFINISHED, "", 20395, PLACE);
        var steps = List.of(entering(QuestState.QUEST_STATE_FINISHED), talk);
        assertNotNull(QuestArrival.placeIn(steps, 20395));
        assertNull(QuestArrival.placeIn(steps, 20404));
    }

    @Test
    void aStepThatOnlyNamesAPersonNeedsAnEntry(@TempDir Path folder) throws Exception {
        assertNull(QuestArrival.parse("17391", 20395));
        assertNull(QuestArrival.parse(PLACE, 20396));
        assertNull(QuestArrival.parse(null, 20396));

        var file = Files.writeString(folder.resolve("a.json"), "[{\"step\":703511,\"pos\":[756,240,660]}]");
        assertEquals(756f, QuestArrival.read(file).get(703511).getX());
        assertTrue(QuestArrival.read(folder.resolve("missing.json")).isEmpty());
    }
}
