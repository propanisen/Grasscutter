package emu.grasscutter.game.player;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.data.excels.scene.SceneTagData;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.utils.JsonUtils;
import java.util.*;
import org.junit.jupiter.api.Test;

class StartingSceneTagsTest {
    private static SceneTagData tag(int id, int scene) {
        return JsonUtils.decode(
                "{\"id\":%d,\"sceneId\":%d,\"isDefaultValid\":true}".formatted(id, scene),
                SceneTagData.class);
    }

    private static final List<SceneTagData> DEFAULTS = List.of(tag(102, 3), tag(1099, 3), tag(2287, 20402));

    private static List<Integer> missing(
            Map<Integer, Set<Integer>> owned, Set<Integer> known, Set<Integer> off) {
        return StartingSceneTags.missing(DEFAULTS, owned, known, off::contains).stream()
                .map(SceneTagData::getId)
                .toList();
    }

    @Test
    void anOlderAccountGetsWhatItNeverHad() {
        // The Jade Chamber was moved by a quest, the other scene came with a newer version.
        assertEquals(List.of(2287), missing(Map.of(3, Set.of(1099, 103)), null, Set.of(102)));
    }

    @Test
    void whatWasGivenOnceStaysOff() {
        assertEquals(List.of(2287), missing(Map.of(3, Set.of(1099)), Set.of(102, 1099), Set.of()));
        assertEquals(List.of(), missing(Map.of(), Set.of(102, 1099, 2287), Set.of()));
    }

    @Test
    void aStepSwitchesOffOnlyWhatItRan() {
        var step =
                JsonUtils.decode(
                        """
                        {"subId":102405,"mainId":1024,"acceptCond":[],"finishCond":[],"failCond":[],
                         "beginExec":[{"type":"QUEST_EXEC_DEL_SCENE_TAG","param":["3","7"]}],
                         "finishExec":[{"type":"QUEST_EXEC_DEL_SCENE_TAG","param":["3","102"]},
                                       {"type":"QUEST_EXEC_ADD_SCENE_TAG","param":["3","103"]}]}
                        """,
                        QuestData.class);
        assertEquals(
                Set.of(), StartingSceneTags.deletedBy(step, QuestState.QUEST_STATE_UNSTARTED));
        assertEquals(
                Set.of(7), StartingSceneTags.deletedBy(step, QuestState.QUEST_STATE_UNFINISHED));
        assertEquals(
                Set.of(7, 102), StartingSceneTags.deletedBy(step, QuestState.QUEST_STATE_FINISHED));
    }
}
