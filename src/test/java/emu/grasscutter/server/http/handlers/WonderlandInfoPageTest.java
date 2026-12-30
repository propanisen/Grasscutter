package emu.grasscutter.server.http.handlers;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.beyond.BeyondWebKeys;
import org.junit.jupiter.api.Test;

final class WonderlandInfoPageTest {
    @Test
    void textsLoseTheSignsOfTheGameAndTheirSurplus() {
        assertEquals("size=99big", WonderlandInfoPage.clean(" <size=99>{big} ", 40));
        assertEquals("abc", WonderlandInfoPage.clean("abcdef", 3));
        assertEquals("", WonderlandInfoPage.clean(null, 3));
    }

    @Test
    void onlyPicturesTheGameCanShow() {
        assertEquals("jpg", WonderlandInfoPage.kind(new byte[] {(byte) 0xff, (byte) 0xd8, 0, 0}));
        assertEquals(
                "png",
                WonderlandInfoPage.kind(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0, 0, 0, 0, 0}));
        assertNull(WonderlandInfoPage.kind("<html></html>".getBytes()));
        assertNull(WonderlandInfoPage.kind(new byte[0]));
    }

    @Test
    void aKeyBelongsToOnePlayerUntilTheEndOfTheGame() {
        var key = BeyondWebKeys.of(4712);
        assertEquals(key, BeyondWebKeys.of(4712));
        assertEquals(4712, BeyondWebKeys.player(key).orElseThrow());
        assertNotEquals(key, BeyondWebKeys.of(4713));
        BeyondWebKeys.close(4712);
        BeyondWebKeys.close(4713);
        assertTrue(BeyondWebKeys.player(key).isEmpty());
    }
}
