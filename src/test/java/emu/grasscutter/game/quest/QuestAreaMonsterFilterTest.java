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
}
