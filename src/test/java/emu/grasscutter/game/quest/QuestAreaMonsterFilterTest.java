package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.world.Position;
import emu.grasscutter.scripts.data.SceneGroup;
import java.util.*;
import org.junit.jupiter.api.Test;

class QuestAreaMonsterFilterTest {
    private static SceneGroup group(int id, float x, float z) {
        var group = SceneGroup.of(id);
        group.pos = new Position(x, 200, z);
        return group;
    }

    @Test
    void readsGroupIdsFromActionParameters() {
        var ids = new HashSet<Integer>();
        QuestAreaMonsterFilter.numbers("3;133302744,2", ids);
        QuestAreaMonsterFilter.numbers("133302739", ids);
        QuestAreaMonsterFilter.numbers("1", ids);
        QuestAreaMonsterFilter.numbers("1333027440", ids);
        QuestAreaMonsterFilter.numbers("80120801", ids);
        assertEquals(Set.of(133302744, 133302739), ids);
    }

    @Test
    void keepsOpenWorldMonstersAwayFromQuestGroups() {
        var quest = group(133302744, 1000, 1000);
        var filter =
                QuestAreaMonsterFilter.of(
                        Set.of(quest.id), id -> id == quest.id ? quest : null, 150);
        var openWorld = group(133302001, 1100, 1000);

        assertTrue(filter.blocks(openWorld, new Position(1100, 260, 1000)));
        assertTrue(filter.blocks(openWorld, new Position(1000, 200, 1149)));
        assertFalse(filter.blocks(openWorld, new Position(1000, 200, 1151)));
        assertFalse(filter.blocks(quest, new Position(1000, 200, 1000)), "quest monsters spawn");
    }

    @Test
    void groupsLoadedOnDemandAlwaysSpawn() {
        var quest = group(133302744, 0, 0);
        var filter = QuestAreaMonsterFilter.of(Set.of(quest.id), id -> quest, 150);
        var dynamic = group(133302002, 0, 0);
        dynamic.dynamic_load = true;
        assertFalse(filter.blocks(dynamic, new Position(0, 0, 0)));
    }

    @Test
    void noQuestNoFilter() {
        var filter = QuestAreaMonsterFilter.none();
        assertTrue(filter.isEmpty());
        assertFalse(filter.blocks(group(133302001, 0, 0), new Position(0, 0, 0)));
        var unknown = QuestAreaMonsterFilter.of(Set.of(133302744), id -> null, 150);
        assertFalse(unknown.blocks(group(133302001, 0, 0), new Position(0, 0, 0)));
    }

    @Test
    void groupsAStepStillToComeUnregistersAreQuestGroups() {
        // Snezhnaya Act I, step 701109: removes the photo bears when it finishes.
        var step =
                emu.grasscutter.utils.JsonUtils.decode(
                        "{\"subId\":701109,\"finishExec\":[{\"type\":\"QUEST_EXEC_UNREGISTER_DYNAMIC_GROUP\",\"param\":[\"133700004\"]}],"
                                + "\"failExec\":[{\"type\":\"QUEST_EXEC_ROLLBACK_QUEST\",\"param\":[\"701108\"]}]}",
                        emu.grasscutter.data.excels.quest.QuestData.class);
        assertEquals(Set.of(133700004), QuestAreaMonsterFilter.unregisteredGroups(step));

        var photoBears = group(133700004, 7269, 8565);
        var filter =
                QuestAreaMonsterFilter.of(
                        QuestAreaMonsterFilter.unregisteredGroups(step), id -> photoBears, 200);
        var wildBears = group(133700017, 7264, 8567);
        assertTrue(filter.blocks(wildBears, new Position(7264, 211, 8567)));
        assertFalse(filter.blocks(photoBears, new Position(7269, 211, 8565)));
    }
}
