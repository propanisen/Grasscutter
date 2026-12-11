package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.PlayerProperty;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class StoryWalkSnapshotTest {
    @Test
    void startPointNamesASnapshot() {
        assertEquals("story", StoryWalkFromChapterTest.snapshotName("snapshot:story"));
        assertEquals("story", StoryWalkFromChapterTest.snapshotName(" snapshot: story "));
        assertNull(StoryWalkFromChapterTest.snapshotName("1001-1306"));
        assertNull(StoryWalkFromChapterTest.snapshotName("prologue"));
        assertNull(StoryWalkFromChapterTest.snapshotName(null));
    }

    @Test
    void snapshotNamesStaySafeDatabaseNames() {
        assertEquals(
                "grasscutter_storywalk_snapshot_story-1", StoryWalkSnapshot.database("story-1"));
        assertThrows(IllegalArgumentException.class, () -> StoryWalkSnapshot.database("a.b"));
        assertThrows(IllegalArgumentException.class, () -> StoryWalkSnapshot.database(""));
        assertThrows(IllegalArgumentException.class, () -> StoryWalkSnapshot.database(null));
    }

    @Test
    @SuppressWarnings("deprecation")
    void savedFieldsAreCopiedAndSessionFieldsAreNot() throws Exception {
        var from = new Player();
        from.getProperties().put(PlayerProperty.PROP_PLAYER_LEVEL.getId(), 45);
        from.getPersonalLineList().add(7);
        from.getOpenStates().put(1, 1);
        from.setPeerId(3);
        var to = new Player();

        StoryWalkSnapshot.copyPersistedFields(from, to);

        assertEquals(45, to.getLevel());
        assertTrue(to.getPersonalLineList().contains(7));
        assertEquals(Map.of(1, 1), to.getOpenStates());
        // The peer id belongs to the running world, not to the saved player.
        assertEquals(0, to.getPeerId());
        // Managers stay the target's own, bound to the target player.
        assertNotSame(from.getQuestManager(), to.getQuestManager());
    }
}
