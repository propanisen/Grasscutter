package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.enums.QuestType;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.scripts.SceneScriptIndex;
import emu.grasscutter.scripts.SceneScriptIndexTestAccess;
import emu.grasscutter.utils.JsonUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArrivalStepsTest {
    private static final String MARKER = "[3_12507:100.5,20.0,-300.25,0.000,86.724,0.000]";
    private SceneScriptIndex index;

    @BeforeEach
    void scripts(@TempDir Path root) throws Exception {
        var scenes = root.resolve("Scene");
        Files.createDirectories(scenes.resolve("3"));
        Files.writeString(
                scenes.resolve("3/scene3_group133000001.lua"),
                "function f(context)\n  ScriptLib.AddQuestProgress(context, \"Q11111101\")\nend\n");
        Files.writeString(
                scenes.resolve("3/scene3_group133000002.lua"),
                "function f(context)\n  local name = base_info.group_id..\"01\"\nend\n");
        this.index = SceneScriptIndexTestAccess.scan(scenes);
    }

    private static QuestData step(String notify, String marker, String radius, String extra) {
        return JsonUtils.decode(
                """
                {"subId":701104,"mainId":7011,"acceptCond":[],"failCond":[],"finishExec":[],
                 "beginExec":[{"type":"QUEST_EXEC_REFRESH_GROUP_SUITE","param":["3","133700006,2"]}],
                 "guide":{"type":"QUEST_GUIDE_LOCATION","param":["%s","%s"],"guideScene":3},
                 "finishCond":[{"type":"QUEST_CONTENT_LUA_NOTIFY","param":[0,0],"param_str":"%s","count":2}]
                 %s}
                """
                        .formatted(marker, radius, notify, extra),
                QuestData.class);
    }

    private static QuestData next() {
        return JsonUtils.decode(
                """
                {"subId":701105,"mainId":7011,"failCond":[],"finishExec":[],"beginExec":[],"finishCond":[],
                 "acceptCond":[{"type":"QUEST_COND_STATE_EQUAL","param":[701104,3]}]}
                """,
                QuestData.class);
    }

    @Test
    void theMissingNotifyIsSentAtTheMarker() {
        var goal = ArrivalSteps.goalOf(step("Q70110401", MARKER, "15", ""), this.index);
        assertNotNull(goal);
        assertEquals(3, goal.scene());
        assertEquals(2, goal.notifies().get("Q70110401"));
        assertTrue(goal.groups().contains(133700006));
        assertTrue(goal.reached(new Position(110, 25, -300)));
        assertFalse(goal.reached(new Position(120, 25, -300)));
        assertFalse(goal.reached(new Position(100, 80, -300))); // far above
    }

    /** Caribert 801010: the marker of the waterfall is a named point of the scene. */
    @Test
    void aMarkerCanNameAPointOfTheScene() {
        var before = ArrivalSteps.points;
        ArrivalSteps.points =
                (scene, name) ->
                        scene == 3 && name.equals("Q801010_guide") ? new Position(1, 2, 3) : null;
        try {
            var goal = ArrivalSteps.goalOf(step("Q70110401", "Q801010_guide", "15", ""), this.index);
            assertNotNull(goal);
            assertEquals(3, goal.z());
            assertNull(ArrivalSteps.goalOf(step("Q70110401", "Q1_guide", "15", ""), this.index));
            assertNull(ArrivalSteps.goalOf(step("Q70110401", "1005", "15", ""), this.index));
        } finally {
            ArrivalSteps.points = before;
        }
    }

    /** Snezhnaya 701122: the marker of a thing has its group, its number and its position. */
    @Test
    void aMarkerCanPointAtAThing() {
        var goal =
                ArrivalSteps.goalOf(
                        step("Q700113", "133700014", "14001\",\"7603.89:236.1132:8269.463", ""),
                        this.index);
        assertNotNull(goal);
        assertEquals(3, goal.scene());
        assertEquals(7603.89f, goal.x(), 0.01f);
        assertEquals(5, goal.radius());
    }

    /** The step only lacks its signal, and the player can end it by going there: no skipping. */
    @Test
    void aStepWithAMarkerIsNotSkipped() {
        assertNull(
                UnplayableQuests.whyUnplayable(
                        step("Q70110401", MARKER, "15", ""), this.index, id -> 0));
        assertNotNull(
                UnplayableQuests.whyUnplayable(
                        step("Q70110401", "", "15", ""), this.index, id -> 0));
    }

    /** Gurabad 303519: the fight has its script, only a group that follows it is missing. */
    @Test
    void aStepIsPlayableWhenOnlyAGroupAfterItIsMissing() {
        var text =
                """
                {"subId":303519,"mainId":3035,"acceptCond":[],"failCond":[],"%s":[],
                 "%s":[{"type":"QUEST_EXEC_NOTIFY_GROUP_LUA","param":["3","133999999"]}],
                 "finishCond":[{"type":"QUEST_CONTENT_LUA_NOTIFY","param":[0,0],"param_str":"Q11111101"}]}
                """;
        var after = JsonUtils.decode(text.formatted("beginExec", "finishExec"), QuestData.class);
        var during = JsonUtils.decode(text.formatted("finishExec", "beginExec"), QuestData.class);
        assertNull(UnplayableQuests.whyUnplayable(after, this.index, id -> 0));
        assertNotNull(UnplayableQuests.whyUnplayable(during, this.index, id -> 0));
    }

    @Test
    void aSearchAreaDoesNotCountAsReachedAtItsEdge() {
        assertEquals(
                25,
                ArrivalSteps.goalOf(step("Q70110401", MARKER, "140", ""), this.index).radius());
        assertEquals(
                10, ArrivalSteps.goalOf(step("Q70110401", MARKER, "0", ""), this.index).radius());
    }

    @Test
    void stepsThatWorkOrMustNotEndAreLeftAlone() {
        // a script sends it; it may be put together at run time; it stands for a failure
        assertNull(ArrivalSteps.goalOf(step("Q11111101", MARKER, "15", ""), this.index));
        assertNull(ArrivalSteps.goalOf(step("13300000201", MARKER, "15", ""), this.index));
        assertNull(ArrivalSteps.goalOf(step("Q70110401Fail", MARKER, "15", ""), this.index));
        assertNull(ArrivalSteps.goalOf(step("Q70110401", "", "15", ""), this.index));
        assertNull(
                ArrivalSteps.goalOf(
                        step("Q70110401", MARKER, "15", ",\"showType\":\"QUEST_HIDDEN\""),
                        this.index));
    }

    @Test
    void onlyStepsThatHoldUpAQuestOfTheRightKind() {
        var waiting = step("Q70110401", MARKER, "15", "");
        var both = List.of(waiting, next());
        assertEquals(
                1, ArrivalSteps.build(both, index, id -> QuestType.WQ, Set.of()).get(3).size());
        assertTrue(ArrivalSteps.build(both, index, id -> QuestType.EQ, Set.of()).isEmpty());
        assertTrue(ArrivalSteps.build(both, index, id -> null, Set.of()).isEmpty());
        assertTrue(ArrivalSteps.build(both, index, id -> QuestType.WQ, Set.of(701104)).isEmpty());
        assertTrue(
                ArrivalSteps.build(List.of(waiting), index, id -> QuestType.WQ, Set.of())
                        .isEmpty());
    }

    @Test
    void aHiddenStepUsesTheMarkerOfTheStepWithTheSameNotify() {
        var shown = step("Q70110401", MARKER, "15", "");
        var hidden = step("Q70110401", "", "", ",\"showType\":\"QUEST_HIDDEN\"");
        var other = step("Q70110499", "", "", ",\"showType\":\"QUEST_HIDDEN\"");
        var goal = ArrivalSteps.sharedGoal(hidden, List.of(hidden, shown), this.index);
        assertNotNull(goal);
        assertTrue(goal.reached(new Position(100, 25, -300)));
        assertNull(ArrivalSteps.sharedGoal(other, List.of(other, shown), this.index));
        assertNull(ArrivalSteps.sharedGoal(hidden, List.of(hidden), this.index));
    }

    @Test
    void aStepPlayedAgainGetsItsSignalOncePerStart() {
        assertEquals(1, ArrivalSteps.missing(1, 0));
        assertEquals(0, ArrivalSteps.missing(1, 2));
        var quest = new GameQuest();
        quest.setStartTime(100);
        assertTrue(quest.firstArrivalSinceStart());
        assertFalse(quest.firstArrivalSinceStart());
        quest.setStartTime(200);
        assertTrue(quest.firstArrivalSinceStart());
    }
}
