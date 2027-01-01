package emu.grasscutter.game.world;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExploreClaimsTest {
    @TempDir Path folder;

    private ExploreClaims open() {
        return new ExploreClaims(folder.resolve("new.json"), folder.resolve("old.json"));
    }

    @Test
    void aChestOnePlayerOpenedStaysForTheOthers() {
        var claims = open();
        assertTrue(claims.add(2, 10378));
        assertFalse(claims.add(2, 10378));
        assertFalse(claims.contains(4, 10378));

        var afterRestart = open();
        assertTrue(afterRestart.contains(2, 10378));
        assertFalse(afterRestart.contains(4, 10378));
    }

    @Test
    void theSharedListOfOlderVersionsStillCounts() throws Exception {
        Files.writeString(folder.resolve("old.json"), "{\"17\":1}");
        assertTrue(open().contains(4, 17));
        assertFalse(open().add(2, 17));
    }

    @Test
    void theClaimsOfAPlayerHoldTheSharedOnesToo() throws Exception {
        Files.writeString(folder.resolve("old.json"), "{\"17\":1}");
        var claims = open();
        claims.add(2, 20001);
        assertEquals(java.util.Set.of(17, 20001), claims.of(2));
        assertEquals(java.util.Set.of(17), claims.of(4));
    }
}
