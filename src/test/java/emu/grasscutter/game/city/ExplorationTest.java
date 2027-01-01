package emu.grasscutter.game.city;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class ExplorationTest {
    @Test
    void openedChestsCountForTheirArea(@TempDir Path folder) throws Exception {
        var file = folder.resolve("exploration.json");
        Files.writeString(file, "{\"10\": [[1, 5001, 2], [2, 5001, 3]], \"11\": [[1, 5002, 5]]}");
        var places = Exploration.load(file);
        var available = Exploration.available(places);
        assertEquals(Map.of(5001, 5, 5002, 5), available);
        var found = Exploration.found(places, Map.of(10, Set.of(2, 99), 12, Set.of(1)));
        assertEquals(Map.of(5001, 3), found);
        assertEquals(60, Exploration.percent(found, available, List.of(5001)));
        assertEquals(30, Exploration.percent(found, available, List.of(5001, 5002)));
        assertEquals(0, Exploration.percent(found, available, List.of(5003)));
    }

    @Test
    void aMissingFileIsNoError(@TempDir Path folder) {
        assertTrue(Exploration.load(folder.resolve("missing.json")).isEmpty());
    }

    @Test
    void theMapShowsTheSamePercentage() {
        for (int total : new int[] {273, 971, 4363, 5341})
            for (int percent = 0; percent <= 100; percent++)
                assertEquals(percent, Exploration.mapPoints(total, percent) * 100 / total);
    }
}
