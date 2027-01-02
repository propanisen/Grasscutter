package emu.grasscutter.utils.lang;

import static org.junit.jupiter.api.Assertions.assertEquals;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Thai text map comes in two parts, all others in one file. */
class TextMapFilesTest {
    @TempDir Path folder;

    @Test
    void takesThePartsWhenThereIsNoWholeFile() throws Exception {
        var one = Files.writeString(folder.resolve("TextMapTH_1.json"), "{\n  \"1\": \"a\",\n  \"2\": \"b\"\n}");
        var two = Files.writeString(folder.resolve("TextMapTH_2.json"), "{\n  \"3\": \"c\"\n}");

        assertEquals(List.of(one, two), Language.textMapFiles(folder, "TH"));
        var wanted = new IntOpenHashSet(new int[] {2, 3});
        assertEquals("b", Language.loadTextMapFile(one, "TH", wanted).get(2));
        assertEquals("c", Language.loadTextMapFile(two, "TH", wanted).get(3));
    }

    @Test
    void takesTheWholeFileFirst() throws Exception {
        var whole = Files.writeString(folder.resolve("TextMapEN.json"), "{}");
        Files.writeString(folder.resolve("TextMapEN_1.json"), "{}");

        assertEquals(List.of(whole), Language.textMapFiles(folder, "EN"));
        assertEquals(List.of(folder.resolve("TextMapXX.json")), Language.textMapFiles(folder, "XX"));
    }
}
