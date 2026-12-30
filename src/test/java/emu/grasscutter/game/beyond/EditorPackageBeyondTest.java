package emu.grasscutter.game.beyond;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EditorPackageBeyondTest {
    @Test
    void onlyTheOriginalIsHandedOut(@TempDir Path folder) throws Exception {
        var good = "the original".getBytes();
        var sum = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(good));
        var offer = new EditorPackage(folder.resolve("editor"), "7.3.0.1", sum, good.length);
        assertTrue(offer.file().isEmpty());

        var file = Files.createDirectories(offer.folder()).resolve("any name.zip");
        Files.write(file, "the 0riginal".getBytes());
        assertTrue(offer.file().isEmpty());
        assertTrue(offer.describe().isEmpty());

        Files.write(offer.folder().resolve("other.zip"), good);
        assertEquals("other.zip", offer.file().orElseThrow().getFileName().toString());
        assertTrue(offer.describe().orElseThrow().contains(sum));
    }

    @Test
    void theOfficialAddressMustBelongToTheVersion() {
        var offer =
                "{\"data\":{\"wpf_packages\":[{\"wpf_package\":{\"version\":\"7.3.0.1\","
                        + "\"url\":\"%s\"}}]}}";
        assertEquals(
                "https://example.org/a.zip",
                EditorPackage.address(offer.formatted("https://example.org/a.zip"), "7.3.0.1")
                        .orElseThrow()
                        .toString());
        assertTrue(
                EditorPackage.address(offer.formatted("https://example.org/a.zip"), "7.4.0.1")
                        .isEmpty());
        assertTrue(
                EditorPackage.address(offer.formatted("http://example.org/a.zip"), "7.3.0.1")
                        .isEmpty());
    }
}
