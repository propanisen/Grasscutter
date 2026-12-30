package emu.grasscutter.game.beyond;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.beyond.WonderlandBlocks.Block;
import emu.grasscutter.game.beyond.WonderlandLevel.*;
import emu.grasscutter.game.world.Position;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WonderlandDraftTest {
    /** 4 wide, 1 high and 6 long; its origin is the middle of its lower side. */
    private static final Block BLOCK =
            new Block(7, "", 0, new float[] {4, 1, 6}, new float[] {0, 0.5f, 0});

    @Test
    void aFloorBeginsInFrontOfTheFeet() {
        var draft = draft();
        draft.put(BLOCK, new Position(10, 100, 10), 3, new float[] {1, 0, 0}, true);
        assertArrayEquals(new float[] {10, 99, 14}, draft.getSelected().pos());
        // Looking along X the block turns with the view, and right is towards -Z.
        draft.put(BLOCK, new Position(10, 100, 10), 88, new float[] {1, 0.5f, 2}, false);
        assertArrayEquals(new float[] {14, 100.5f, 8}, draft.getSelected().pos());
        assertEquals(90, draft.getSelected().rot()[1]);
    }

    @Test
    void copiesAndChangesCanBeUndone() {
        var draft = draft();
        draft.put(BLOCK, new Position(0, 100, 0), 0, new float[] {0, 0, 0}, true);
        draft.copy(3, 180, new float[] {6, 0, 0});
        assertEquals(5, draft.getLevel().objects().size());
        assertEquals(-15, draft.getSelected().pos()[2]);
        draft.move(0, new float[] {0, -20, 0});
        assertEquals(79 - 12, draft.getLevel().fallHeight());
        draft.turn(-90);
        assertEquals(270, draft.getSelected().rot()[1]);
        draft.remove();
        assertNull(draft.getSelected());
        assertEquals(4, draft.getLevel().objects().size());
        for (int i = 0; i < 5; i++) assertTrue(draft.undo());
        assertFalse(draft.undo());
        assertEquals(1, draft.getLevel().objects().size());
    }

    @Test
    void aBlockAheadCanBeSelected() {
        var draft = draft();
        draft.put(BLOCK, new Position(0, 100, 0), 90, new float[] {10, 0, 0}, true);
        var far = draft.getSelected();
        assertNotSame(far, draft.pick(new Position(0, 100, 0), 90, 0).orElseThrow());
        assertSame(far, draft.pick(new Position(0, 100, 0), 90, 12).orElseThrow());
    }

    @Test
    void theFileCanBeReadAgain(@TempDir Path folder) throws Exception {
        var draft = draft();
        draft.checkpoint(new Point(new float[] {0, 100.1f, -5}, new float[3], 3));
        var level = draft.getLevel().withRewards(List.of(new Reward(233, 10)));
        var file = WonderlandLevels.freeFile(folder, level);
        assertEquals("my_first_world.json", file.getFileName().toString());
        var text = WonderlandLevels.toJson(level);
        assertTrue(text.contains("[0.0, 100.1, -5.0]"), text);
        Files.writeString(file, text);
        assertEquals("my_first_world_2.json", WonderlandLevels.freeFile(folder, level).getFileName().toString());
        var read = WonderlandLevels.load(folder).get(5L);
        assertEquals(level.name(), read.name());
        assertEquals(level.rewards(), read.rewards());
        assertArrayEquals(level.checkpoints().get(0).pos(), read.checkpoints().get(0).pos());
    }

    private static WonderlandDraft draft() {
        return new WonderlandDraft(
                new WonderlandLevel(
                        5, 1, "My first world!", "me", "", "", "Other", List.of(), null,
                        new Point(new float[] {0, 100, 0}, new float[3], 0), 80,
                        List.of(new Placed(7, new float[] {0, 99, 0}, new float[3])),
                        List.of(), List.of(), List.of(), List.of(), 0, false, false, false));
    }
}
