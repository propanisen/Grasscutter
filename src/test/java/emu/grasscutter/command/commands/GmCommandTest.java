package emu.grasscutter.command.commands;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.world.OculusIndex.Oculus;
import emu.grasscutter.game.world.Position;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GmCommandTest {
    private static Oculus oculus(int configId, int itemId) {
        return new Oculus(3, 100, configId, 70500000, itemId, new Position(0, 0, 0));
    }

    private final List<Oculus> all =
            List.of(oculus(1, 107001), oculus(2, 107001), oculus(3, 107003), oculus(4, 107015));

    @Test
    void collectSkipsWhatWasCollectedAndKeepsToTheRegion() {
        var collected = Set.of("3:100:1");
        assertEquals(List.of(all.get(1)), GmCommand.pending(all, collected, "mondstadt"));
        assertEquals(3, GmCommand.pending(all, collected, "all").size());
        assertEquals(List.of(all.get(3)), GmCommand.pending(all, collected, "other"));
    }

    @Test
    void statusCountsPerRegionInMapOrder() {
        var tally = GmCommand.tally(all, Set.of("3:100:1", "3:100:3"));
        assertEquals(List.of("mondstadt", "liyue", "other"), List.copyOf(tally.keySet()));
        assertArrayEquals(new int[] {1, 2}, tally.get("mondstadt"));
        assertArrayEquals(new int[] {1, 1}, tally.get("liyue"));
        assertArrayEquals(new int[] {0, 1}, tally.get("other"));
    }

    @Test
    void theGmCommandNeedsNoPermission() {
        var metadata = GmCommand.class.getAnnotation(emu.grasscutter.command.Command.class);
        assertEquals("", metadata.permission());
        assertEquals("gm", metadata.label());
    }

    @Test
    void playersCanSkipTheirOwnQuestSteps() {
        var quest = new GmCommand().createCommandLine(null, null).getSubcommands().get("quest");
        assertNotNull(quest);
        assertTrue(quest.getSubcommands().containsKey("skip"));
        assertTrue(GmCommand.SUBCOMMANDS.getLast().startsWith("gm quest skip"));
    }
}
