package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StepTriggersTest {
    @Test
    void oneStepCanLoadSeveralGroups(@TempDir Path folder) throws Exception {
        var file = folder.resolve("triggers.json");
        Files.writeString(
                file,
                "[{\"subId\":5,\"scene\":3,\"group\":10},{\"subId\":5,\"scene\":102,\"group\":11},{\"subId\":6,\"scene\":3,\"group\":10,\"start\":true},{\"subId\":7,\"scene\":3,\"group\":10,\"suite\":2}]");
        var read = StepTriggers.read(file);
        assertEquals(
                List.of(new StepTriggers.Trigger(5, 3, 10, false, 0), new StepTriggers.Trigger(5, 102, 11, false, 0)),
                read.get(5));
        assertEquals(3, read.size());
        assertTrue(read.get(5).get(0).loads());
        // Telling a loaded group that a step starts, or changing its suite, does not load it.
        assertFalse(read.get(6).get(0).loads());
        assertFalse(read.get(7).get(0).loads());
        assertTrue(StepTriggers.read(folder.resolve("missing.json")).isEmpty());
    }
}
