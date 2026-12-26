package emu.grasscutter.utils;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PackDataTest {
    @TempDir Path folder;

    @Test
    void aFileTheOwnerChangedWinsOverThePack() throws Exception {
        var pack = folder.resolve("pack.json");
        var data = folder.resolve("data.json");
        assertNull(PackData.choose("Spawns.json", pack, data));
        Files.writeString(data, "[1]");
        assertEquals(data, PackData.choose("Spawns.json", pack, data));
        Files.writeString(pack, "[2]");
        assertEquals(data, PackData.choose("Spawns.json", pack, data));
        Files.delete(data);
        assertEquals(pack, PackData.choose("Spawns.json", pack, data));
    }

    @Test
    void anUntouchedFileOfAnOlderReleaseGivesWayToThePack() throws Exception {
        var pack = folder.resolve("pack.json");
        var data = folder.resolve("data.json");
        Files.writeString(pack, "{}");
        // The defaults in the jar hold the boss tags exactly as v7.3.0-12 had them in data/.
        try (var in = getClass().getResourceAsStream("/defaults/data/boss-drop-tags.json")) {
            Files.copy(in, data);
        }
        assertEquals(pack, PackData.choose("boss-drop-tags.json", pack, data));
        Files.writeString(data, "\n", StandardOpenOption.APPEND);
        Files.setLastModifiedTime(data, java.nio.file.attribute.FileTime.fromMillis(1000));
        assertEquals(data, PackData.choose("boss-drop-tags.json", pack, data));
    }
}
