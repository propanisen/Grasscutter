package emu.grasscutter.game.gcg;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.TalkConfigData;
import emu.grasscutter.data.excels.gcg.*;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.net.proto.GCGDuelMessages.GCGLevelType;
import emu.grasscutter.utils.JsonUtils;
import java.util.List;
import org.junit.jupiter.api.*;

/** Which conversations end at the card table. */
final class GcgSystemTest {
    private static final QuestData LESSONS =
            step(7066505, "\"type\": \"QUEST_CONTENT_GCG_GUIDE_PROGRESS\", \"param\": [1, 0]", "1061");
    private static final QuestData LOST =
            step(7066519, "\"type\": \"QUEST_CONTENT_GCG_GUIDE_PROGRESS\", \"param\": [1, 0]", null);
    private static final QuestData BEFORE =
            step(7066504, "\"type\": \"QUEST_CONTENT_FINISH_PLOT\", \"param\": [7066504, 0]", "1061");

    @BeforeAll
    static void lessons() {
        GameData.getGcgGameGroupDataMap()
                .put(1, new Gson().fromJson("{\"id\": 1, \"levelList\": [30101, 30102]}", GcgGameGroupData.class));
    }

    @AfterAll
    static void clean() {
        GameData.getGcgGameGroupDataMap().remove(1);
        for (int id : List.of(7066504, 7066505, 7066519)) GameData.getQuestDataMap().remove(id);
    }

    private static QuestData step(int id, String condition, String npc) {
        var guide =
                npc == null
                        ? ""
                        : ", \"guide\": {\"type\": \"QUEST_GUIDE_NPC\", \"param\": [\"" + npc + "\"]}";
        var step =
                JsonUtils.decode(
                        "{\"subId\": %d, \"mainId\": 70665, \"finishCond\": [{%s}]%s}"
                                .formatted(id, condition, guide),
                        QuestData.class);
        GameData.getQuestDataMap().put(id, step);
        return step;
    }

    private static TalkConfigData talk(int id, int npc, int... steps) {
        var conditions = new StringBuilder();
        for (int step : steps) {
            if (!conditions.isEmpty()) conditions.append(',');
            conditions
                    .append("{\"type\": \"QUEST_COND_STATE_EQUAL\", \"param\": [\"")
                    .append(step)
                    .append("\", \"2\"]}");
        }
        var talk =
                JsonUtils.decode(
                        "{\"id\": %d, \"questId\": 70665, \"npcId\": [%d], \"beginCond\": [%s, {\"param\": [\"\", \"\"]}]}"
                                .formatted(id, npc, conditions),
                        TalkConfigData.class);
        talk.onLoad();
        return talk;
    }

    @Test
    void whoLearnsTheGamePlaysAlone() {
        var guide = GCGLevelType.GCG_LEVEL_TYPE_GUIDE_GROUP;
        assertFalse(GcgSystem.allowsAuto(new GcgSystem.Level(guide, 1, 30101)));
        assertFalse(
                GcgSystem.allowsAuto(
                        new GcgSystem.Level(GCGLevelType.GCG_LEVEL_TYPE_QUEST, 7066507, 30111)));
        assertTrue(
                GcgSystem.allowsAuto(new GcgSystem.Level(GCGLevelType.GCG_LEVEL_TYPE_WORLD, 3, 11001)));
    }

    @Test
    void someOpponentsWaitForAQuest() {
        var map = GameData.getGcgWorldLevelDataMap();
        var before = new java.util.HashMap<>(map);
        map.clear();
        try {
            var gson = new Gson();
            map.put(3, gson.fromJson("{\"id\": 3, \"levelId\": 11001, \"talkId\": 6143709}", GcgWorldLevelData.class));
            map.put(
                    50,
                    gson.fromJson(
                            "{\"id\": 50, \"unlockCond\": \"GCG_LEVEL_UNLOCK_QUEST\", \"unlockParam\": 2013}",
                            GcgWorldLevelData.class));
            assertEquals(List.of(3), GcgSystem.opponents(quest -> false));
            assertEquals(List.of(3, 50), GcgSystem.opponents(quest -> quest == 2013));
            assertEquals(11001, GcgSystem.levelOf(GCGLevelType.GCG_LEVEL_TYPE_WORLD, 3, 0));
        } finally {
            map.clear();
            map.putAll(before);
        }
    }

    @Test
    void theTeachersTalkStartsTheLessons() {
        var level = GcgSystem.duelAfter(talk(7066508, 1061, 7066505, 7066519), List.of(LESSONS, LOST));
        assertNotNull(level);
        assertEquals(GCGLevelType.GCG_LEVEL_TYPE_GUIDE_GROUP, level.type());
        assertEquals(1, level.configId());
        assertEquals(30101, level.id());
    }

    @Test
    void theTalkBeforeTheLessonsDoesNot() {
        assertNull(GcgSystem.duelAfter(talk(7066507, 1061, 7066504), List.of(LESSONS, LOST)));
    }

    @Test
    void peopleStandingAroundDoNot() {
        assertNull(GcgSystem.duelAfter(talk(7066510, 1019, 7066505), List.of(LESSONS, LOST)));
    }

    @Test
    void aStepThatIsOnlyADuelStartsIt() {
        var games = GameData.getGcgGameDataMap();
        var old = games.get(50101);
        games.put(50101, new Gson().fromJson("{\"id\": 50101}", GcgGameData.class));
        try {
            var win = "\"type\": \"QUEST_CONTENT_GCG_LEVEL_WIN\", \"param\": [50101, 1]";
            var level = GcgSystem.duelOf(step(7321969, win, null));
            assertNotNull(level);
            assertEquals(GCGLevelType.GCG_LEVEL_TYPE_QUEST, level.type());
            assertEquals(7321969, level.configId());
            assertEquals(50101, level.id());
            // Here the talk with somebody leads to the duel, and this one only counts a loss.
            assertNull(GcgSystem.duelOf(step(7321946, win, "20845")));
            assertNull(GcgSystem.duelOf(step(7321947, win.replace(", 1]", ", 2]"), null)));
            assertNull(GcgSystem.duelOf(BEFORE));
        } finally {
            if (old == null) games.remove(50101);
            else games.put(50101, old);
            for (int id : List.of(7321969, 7321946, 7321947)) GameData.getQuestDataMap().remove(id);
        }
    }

    @Test
    void nothingStartsOnceTheLessonsAreOver() {
        assertNull(GcgSystem.duelAfter(talk(7066508, 1061, 7066505), List.of(BEFORE)));
    }

    @Test
    void theTeacherDoesNotLetTheServerPlay() {
        assertTrue(
                GcgSystem.isLesson(
                        new GcgSystem.Level(GCGLevelType.GCG_LEVEL_TYPE_GUIDE_GROUP, 1, 30101)));
        assertFalse(
                GcgSystem.isLesson(new GcgSystem.Level(GCGLevelType.GCG_LEVEL_TYPE_QUEST, 1, 30111)));
    }
}
