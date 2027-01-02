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
    void aTalkOfTheClientNeedsNoScript() {
        // Snezhnaya 703606: the talk starts in the client, group 133302739 stands for a missing one.
        var before = UnplayableQuests.startsWithoutGroups;
        UnplayableQuests.startsWithoutGroups = (talk, groups) -> talk == 703606;
        try {
            var text =
                    "\"finishCond\":[{\"type\":\"QUEST_CONTENT_COMPLETE_TALK\",\"param\":[%d,0]}],\"finishExec\":[{\"type\":\"QUEST_EXEC_REFRESH_GROUP_SUITE\",\"param\":[\"3\",\"133302739,1\"]}]";
            assertNull(why(step(703606, 7036, text.formatted(703606))));
            assertEquals(
                    "group 133302739 has no script",
                    why(step(703607, 7036, text.formatted(703607))));
        } finally {
            UnplayableQuests.startsWithoutGroups = before;
        }
    }

    @Test
    void anArchonStepWhoseSignalNobodySendsDoesNotHoldThePlayer(
            @org.junit.jupiter.api.io.TempDir java.nio.file.Path root) throws Exception {
        var folder = java.nio.file.Files.createDirectories(root.resolve("Scene/3"));
        java.nio.file.Files.writeString(
                folder.resolve("scene3_group133002202.lua"),
                "ScriptLib.AddQuestProgress(context, \"Q601621\")");
        var index = SceneScriptIndexTestAccess.scan(root.resolve("Scene"));
        // 601618: the fight's enemy is missing from scene 20289, and so is its script.
        var wait =
                "\"finishCond\":[{\"type\":\"QUEST_CONTENT_LUA_NOTIFY\",\"param\":[0,0],\"param_str\":\"%s\",\"count\":1}]";
        var after =
                "\"acceptCond\":[{\"type\":\"QUEST_COND_STATE_EQUAL\",\"param\":[%d,3]}]";
        var quests =
                List.of(
                        step(601618, 6016, wait.formatted("Q601618")),
                        step(601628, 6016, after.formatted(601618)),
                        step(601621, 6016, wait.formatted("Q601621")),
                        step(601622, 6016, after.formatted(601621)),
                        step(600128, 6001, wait.formatted("600115fail")),
                        step(600129, 6001, after.formatted(600128)),
                        step(401222, 4012, wait.formatted("4015work22222")),
                        step(700501, 7005, wait.formatted("Q700501")),
                        step(700502, 7005, after.formatted(700501)),
                        step(500501, 5005, wait.formatted("Q500501")),
                        step(500502, 5005, after.formatted(500501)));
        var types = new Int2ObjectOpenHashMap<QuestType>();
        for (int main : new int[] {6016, 6001, 4012, 5005}) types.put(main, QuestType.AQ);
        types.put(7005, QuestType.WQ);
        var before = UnplayableQuests.answeredByTalks;
        UnplayableQuests.answeredByTalks = () -> java.util.Set.of(500501);
        try {
            var table =
                    UnplayableQuests.build(
                            index, quests, types, UnplayableQuestsTest::dungeonScene, m -> false);
            assertEquals("nothing sends notify Q601618", table.reason(601618));
            assertNull(table.reason(601621), "a script sends it");
            assertNull(table.reason(600128), "a lost game");
            assertNull(table.reason(401222), "no step waits for it");
            assertNull(table.reason(700501), "world quest");
            assertNull(table.reason(500501), "a talk sends it");
        } finally {
            UnplayableQuests.answeredByTalks = before;
        }
    }

    @Test
    void notifyFromAMissingGroupOfTheSameQuestCannotBePlayed() {
        // Caribert 800921 waits for "13330272801" from group 133302728, which 800918 drops.
        var wait =
                step(
                        800921,
                        8009,
                        "\"finishCond\":[{\"type\":\"QUEST_CONTENT_LUA_NOTIFY\",\"param\":[0,0],\"param_str\":\"13330272801\",\"count\":1}]");
        var drop =
                step(
                        800918,
                        8009,
                        "\"finishExec\":[{\"type\":\"QUEST_EXEC_UNREGISTER_DYNAMIC_GROUP\",\"param\":[\"133302728\"]}]");
        var types = new Int2ObjectOpenHashMap<QuestType>();
        types.put(8009, QuestType.AQ);
        var table =
                UnplayableQuests.build(
                        INDEX,
                        List.of(wait, drop),
                        types,
                        UnplayableQuestsTest::dungeonScene,
                        m -> false);
        assertEquals("group 133302728 has no script (notify 13330272801)", table.reason(800921));
        assertNull(table.reason(800918));
        // A name that only looks like a group of no quest action is left alone.
        assertNull(
                why(
                        step(
                                42702,
                                427,
                                "\"finishCond\":[{\"type\":\"QUEST_CONTENT_LUA_NOTIFY\",\"param\":[0,0],\"param_str\":\"11330041481\",\"count\":1}]")));
    }

    @Test
    void aStepWithAnotherWayToFinishStaysPlayable() {
        // Either a missing domain or a talk: the talk is enough.
        var either =
                step(
                        100105,
                        1001,
                        "\"finishCondComb\":\"LOGIC_OR\",\"finishCond\":[{\"type\":\"QUEST_CONTENT_FINISH_DUNGEON\",\"param\":[1175,0]},{\"type\":\"QUEST_CONTENT_COMPLETE_TALK\",\"param\":[100105,0]}]");
        assertNull(why(either));
        var both =
                step(
                        100106,
                        1001,
                        "\"finishCondComb\":\"LOGIC_AND\",\"finishCond\":[{\"type\":\"QUEST_CONTENT_FINISH_DUNGEON\",\"param\":[1175,0]},{\"type\":\"QUEST_CONTENT_COMPLETE_TALK\",\"param\":[100106,0]}]");
        assertEquals("domain 1175 (scene 20180) has no scene scripts", why(both));
    }

    @Test
    void waitingForAStepThatStartsLaterDoesNotHelp() {
        // Like Caribert 800917: a notify from a group without a script (133302739 in the test
        // index), or step 800922 finished - but 800922 only starts after 800917.
        var fight =
                step(
                        800917,
                        8009,
                        "\"finishCondComb\":\"LOGIC_OR\",\"finishCond\":[{\"type\":\"QUEST_CONTENT_LUA_NOTIFY\",\"param\":[0,0],\"param_str\":\"13330273902\",\"count\":1},{\"type\":\"QUEST_CONTENT_QUEST_STATE_EQUAL\",\"param\":[800922,3]}]");
        var later =
                step(
                        800922,
                        8009,
                        "\"acceptCond\":[{\"type\":\"QUEST_COND_STATE_EQUAL\",\"param\":[800917,3]}]");
        var parallel = step(800922, 8009, "");
        var drop =
                step(
                        800918,
                        8009,
                        "\"finishExec\":[{\"type\":\"QUEST_EXEC_UNREGISTER_DYNAMIC_GROUP\",\"param\":[\"133302739\"]}]");
        var types = new Int2ObjectOpenHashMap<QuestType>();
        types.put(8009, QuestType.AQ);

        var loop =
                UnplayableQuests.build(
                        INDEX,
                        List.of(fight, later, drop),
                        types,
                        UnplayableQuestsTest::dungeonScene,
                        m -> false);
        assertEquals("group 133302739 has no script (notify 13330273902)", loop.reason(800917));

        var noLoop =
                UnplayableQuests.build(
                        INDEX,
                        List.of(fight, parallel, drop),
                        types,
                        UnplayableQuestsTest::dungeonScene,
                        m -> false);
        assertNull(noLoop.reason(800917));
    }

    @Test
    void aCutsceneIntoAnEmptySceneCannotBePlayed() {
        var plot =
                step(
                        800909,
                        8009,
                        "\"finishCond\":[{\"type\":\"QUEST_CONTENT_FINISH_PLOT\",\"param\":[800909,0]}]");
        var inHouse =
                step(
                        800908,
                        8009,
                        "\"acceptCond\":[{\"type\":\"QUEST_COND_STATE_EQUAL\",\"param\":[800909,3]}],\"guide\":{\"guideScene\":20180}");
        var otherPlot =
                step(
                        100107,
                        1001,
                        "\"finishCond\":[{\"type\":\"QUEST_CONTENT_FINISH_PLOT\",\"param\":[100107,0]}]");
        var outside =
                step(
                        100108,
                        1001,
                        "\"acceptCond\":[{\"type\":\"QUEST_COND_STATE_EQUAL\",\"param\":[100107,3]}],\"guide\":{\"guideScene\":3}");
        var types = new Int2ObjectOpenHashMap<QuestType>();
        types.put(8009, QuestType.AQ);
        types.put(1001, QuestType.AQ);
        var table =
                UnplayableQuests.build(
                        INDEX,
                        List.of(plot, inHouse, otherPlot, outside),
                        types,
                        UnplayableQuestsTest::dungeonScene,
                        m -> false);
        assertEquals(
                "its cutscene leads into scene 20180, which has no scene scripts",
                table.reason(800909));
        assertNull(table.reason(100107));
    }

    @Test
    void aCutsceneIntoAnEmptyDomainCannotBePlayed() {
        var plot =
                step(
                        801214,
                        8012,
                        "\"finishCond\":[{\"type\":\"QUEST_CONTENT_FINISH_PLOT\",\"param\":[801214,0]}]");
        var cavern =
                step(
                        801222,
                        8012,
                        "\"acceptCond\":[{\"type\":\"QUEST_COND_STATE_EQUAL\",\"param\":[801214,3]}],\"finishCond\":[{\"type\":\"QUEST_CONTENT_ENTER_DUNGEON\",\"param\":[1175,0]}]");
        var types = new Int2ObjectOpenHashMap<QuestType>();
        types.put(8012, QuestType.AQ);
        var table =
                UnplayableQuests.build(
                        INDEX,
                        List.of(plot, cavern),
                        types,
                        UnplayableQuestsTest::dungeonScene,
                        m -> false);
        assertEquals(
                "its cutscene leads into domain 1175, which has no scene scripts",
                table.reason(801214));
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
        assertEquals("main quest 8009 waits for it", table.keepReason(70002));
        assertEquals("its reward cannot be had elsewhere", table.keepReason(70003));
        assertEquals("unlocks an area, waypoint, open state or gliding", table.keepReason(70005));
        assertNull(table.keepReason(70001));
    }

    @Test
    void storyAndWorldQuestsSkipStepsEventsDoNot() {
        assertTrue(UnplayableQuests.skipsSteps(QuestType.AQ));
        assertTrue(UnplayableQuests.skipsSteps(QuestType.LQ));
        assertTrue(UnplayableQuests.skipsSteps(QuestType.WQ));
        assertFalse(UnplayableQuests.skipsSteps(QuestType.EQ));
        assertFalse(UnplayableQuests.skipsSteps(null));
    }

    @Test
    void archonQuestsHaveNoTypeInTheData() {
        var main =
                JsonUtils.decode(
                        "{\"id\":8009,\"series\":1308}",
                        emu.grasscutter.data.binout.MainQuestData.class);
        assertEquals(QuestType.AQ, UnplayableQuests.typeOf(main));
    }

    @Test
    void aStepThatOnlyWaitsForTalksMissingFromTheTalkDataCannotFinish() {
        var previous = UnplayableQuests.talkKnown;
        UnplayableQuests.talkKnown = id -> id == 1100802;
        try {
            // A Teapot to Call Home, step 1100803: talk 1100803 has only its dialog line left.
            var missing =
                    step(
                            1100803,
                            11008,
                            "\"finishCond\":[{\"type\":\"QUEST_CONTENT_COMPLETE_TALK\",\"param\":[1100803,0]}]");
            assertEquals(
                    "talk 1100803 is missing from the talk data",
                    UnplayableQuests.missingTalkReason(missing));

            var known =
                    step(
                            1100802,
                            11008,
                            "\"finishCond\":[{\"type\":\"QUEST_CONTENT_COMPLETE_TALK\",\"param\":[1100802,0]}]");
            assertNull(UnplayableQuests.missingTalkReason(known));

            // Either talk may finish the step: one that exists keeps it playable.
            var either =
                    step(
                            1,
                            11008,
                            "\"finishCondComb\":\"LOGIC_OR\",\"finishCond\":["
                                    + "{\"type\":\"QUEST_CONTENT_COMPLETE_TALK\",\"param\":[1100803,0]},"
                                    + "{\"type\":\"QUEST_CONTENT_COMPLETE_TALK\",\"param\":[1100802,0]}]");
            assertNull(UnplayableQuests.missingTalkReason(either));

            // A step that waits for something else as well is left alone.
            var mixed =
                    step(
                            2,
                            11008,
                            "\"finishCond\":[{\"type\":\"QUEST_CONTENT_COMPLETE_TALK\",\"param\":[1100803,0]},"
                                    + "{\"type\":\"QUEST_CONTENT_FINISH_PLOT\",\"param\":[1,0]}]");
            assertNull(UnplayableQuests.missingTalkReason(mixed));
        } finally {
            UnplayableQuests.talkKnown = previous;
        }
    }

    @Test
    void whatPlaysInsideADomainThatCannotBeEnteredIsLeftOut() {
        String after = "\"acceptCond\":[{\"type\":\"QUEST_COND_STATE_EQUAL\",\"param\":[%d,3]}]";
        var steps =
                List.of(
                        step(
                                7612205,
                                76122,
                                "\"finishCond\":[{\"type\":\"QUEST_CONTENT_ENTER_DUNGEON\",\"param\":[1175,0]}]"),
                        step(7612204, 76122, after.formatted(7612205)),
                        step(7612202, 76122, after.formatted(7612204)),
                        // Its marker leads back to the open world.
                        step(
                                7612206,
                                76122,
                                after.formatted(7612202)
                                        + ",\"guide\":{\"param\":[\"[3_1:1,2,3]\"],\"guideScene\":3}"));
        var types = new Int2ObjectOpenHashMap<QuestType>();
        types.put(76122, QuestType.WQ);
        var table =
                UnplayableQuests.build(
                        INDEX, steps, types, UnplayableQuestsTest::dungeonScene, m -> false);
        assertNotNull(table.reason(7612204));
        assertNotNull(table.reason(7612202));
        assertNull(table.reason(7612206));
        types.put(76122, QuestType.AQ);
        table =
                UnplayableQuests.build(
                        INDEX, steps, types, UnplayableQuestsTest::dungeonScene, m -> false);
        assertNull(table.reason(7612204));
    }

    @Test
    void listedStepsAreSkippedToo(@org.junit.jupiter.api.io.TempDir java.nio.file.Path folder)
            throws Exception {
        var file = folder.resolve("quest_skips.json");
        java.nio.file.Files.writeString(
                file, "[{\"missing\":\"the talk partner\",\"steps\":[703606,999]}]");
        var table =
                new UnplayableQuests(
                        new Int2ObjectOpenHashMap<>(),
                        new IntOpenHashSet(),
                        new IntOpenHashSet(),
                        new Int2ObjectOpenHashMap<>());
        table.addListed(
                UnplayableQuests.readListed(file),
                id -> id == 703606 ? step(703606, 7036, "") : null);
        assertEquals("the talk partner is missing", table.reason(703606));
        assertTrue(table.isBroken(7036));
        assertNull(table.reason(999));
        assertTrue(UnplayableQuests.readListed(folder.resolve("none.json")).isEmpty());
    }
}
