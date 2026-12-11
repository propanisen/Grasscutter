package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.enums.QuestType;
import emu.grasscutter.scripts.SceneScriptIndex;
import emu.grasscutter.scripts.SceneScriptIndexTestAccess;
import emu.grasscutter.utils.JsonUtils;
import it.unimi.dsi.fastutil.ints.*;
import java.util.List;
import org.junit.jupiter.api.Test;

class UnplayableQuestsTest {
    // Scene 3 and domain scene 20100 have block scripts, scene 20180 has none.
    private static final SceneScriptIndex INDEX = SceneScriptIndexTestAccess.index();

    private static QuestData step(int sub, int main, String extra) {
        return JsonUtils.decode(
                """
                {"subId":%d,"mainId":%d,"order":1,"acceptCond":[],"failCond":[],
                 "beginExec":[],"finishExec":[],"finishCond":[]%s}
                """
                        .formatted(sub, main, extra.isEmpty() ? "" : "," + extra),
                QuestData.class);
    }

    private static int dungeonScene(int dungeon) {
        return switch (dungeon) {
            case 1175 -> 20180;
            case 1100 -> 20100;
            default -> -1;
        };
    }

    private static String why(QuestData quest) {
        return UnplayableQuests.whyUnplayable(quest, INDEX, UnplayableQuestsTest::dungeonScene);
    }

    @Test
    void domainWithoutScriptsCannotBePlayed() {
        var quest =
                step(
                        801114,
                        8011,
                        "\"finishCond\":[{\"type\":\"QUEST_CONTENT_FINISH_DUNGEON\",\"param\":[1175,0]}]");
        assertEquals("domain 1175 (scene 20180) has no scene scripts", why(quest));
        var fine =
                step(
                        100101,
                        1001,
                        "\"finishCond\":[{\"type\":\"QUEST_CONTENT_ENTER_DUNGEON\",\"param\":[1100,0]}]");
        assertNull(why(fine));
    }

    @Test
    void guideIntoAnEmptySceneCannotBePlayed() {
        assertEquals(
                "scene 20180 has no scene scripts",
                why(step(801002, 8010, "\"guide\":{\"guideScene\":20180}")));
        assertNull(why(step(100102, 1001, "\"guide\":{\"guideScene\":3}")));
    }

    @Test
    void actionOnAMissingGroupCannotBePlayed() {
        // Caribert's sphere: the talk partner lives in group 133302739, which has no script.
        var sphere =
                step(
                        800911,
                        8009,
                        "\"finishExec\":[{\"type\":\"QUEST_EXEC_NOTIFY_GROUP_LUA\",\"param\":[\"3\",\"133302739\"]}]");
        assertEquals("group 133302739 has no script", why(sphere));
        var present =
                step(
                        100103,
                        1001,
                        "\"beginExec\":[{\"type\":\"QUEST_EXEC_REFRESH_GROUP_SUITE\",\"param\":[\"3\",\"133002202,2\"]}]");
        assertNull(why(present));
        // Dropping a group is fine even when it has no script.
        var unregister =
                step(
                        100104,
                        1001,
                        "\"finishExec\":[{\"type\":\"QUEST_EXEC_UNREGISTER_DYNAMIC_GROUP\",\"param\":[\"133302739\"]}]");
        assertNull(why(unregister));
    }

    @Test
    void worldQuestsAreDroppedOnlyWhenNothingNeedsThem() {
        var types = new Int2ObjectOpenHashMap<QuestType>();
        types.put(8009, QuestType.AQ);
        types.put(70001, QuestType.WQ); // broken, nothing needs it
        types.put(70002, QuestType.WQ); // broken, the archon quest waits for it
        types.put(70003, QuestType.WQ); // broken, gives a namecard
        types.put(70004, QuestType.WQ); // broken, only a dropped world quest waits for it
        types.put(70005, QuestType.WQ); // broken, opens a waypoint
        var broken = "\"guide\":{\"guideScene\":20180}";
        var quests =
                List.of(
                        step(
                                800901,
                                8009,
                                "\"acceptCond\":[{\"type\":\"QUEST_COND_STATE_EQUAL\",\"param\":[7000201,3]}]"),
                        step(7000101, 70001, broken),
                        step(7000201, 70002, broken),
                        step(7000301, 70003, broken),
                        step(7000401, 70004, broken),
                        step(
                                7000102,
                                70001,
                                "\"acceptCond\":[{\"type\":\"QUEST_COND_STATE_EQUAL\",\"param\":[7000401,3]}]"),
                        step(
                                7000501,
                                70005,
                                broken
                                        + ",\"finishExec\":[{\"type\":\"QUEST_EXEC_UNLOCK_POINT\",\"param\":[\"3\",\"7\"]}]"));
        var table =
                UnplayableQuests.build(
                        INDEX,
                        quests,
                        types,
                        UnplayableQuestsTest::dungeonScene,
                        main -> main == 70003);

        assertTrue(table.isBlocked(70001));
        assertFalse(table.isBlocked(70002));
        assertFalse(table.isBlocked(70003));
        assertTrue(table.isBlocked(70004));
        assertFalse(table.isBlocked(70005));
        assertFalse(table.isBlocked(8009));
        assertTrue(table.isBroken(70002));
        assertEquals("scene 20180 has no scene scripts", table.reason(7000201));
        assertNull(table.reason(800901));
    }

    @Test
    void storyAndWorldQuestsSkipStepsEventsDoNot() {
        assertTrue(UnplayableQuests.skipsSteps(QuestType.AQ));
        assertTrue(UnplayableQuests.skipsSteps(QuestType.LQ));
        assertTrue(UnplayableQuests.skipsSteps(QuestType.WQ));
        assertFalse(UnplayableQuests.skipsSteps(QuestType.EQ));
        assertFalse(UnplayableQuests.skipsSteps(null));
    }
}
