package emu.grasscutter.game.beyond;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.beyond.BeyondEditorFiles.Kind;
import emu.grasscutter.net.proto.BeyondLevel._BeyondLevelPlayFile;
import org.junit.jupiter.api.Test;

final class BeyondEditorTrialTest {
    private static String open(int uid) {
        var url = BeyondEditorFiles.open(uid, Kind.TRIAL);
        return url.substring(url.lastIndexOf('/') + 1);
    }

    @Test
    void onlyAKeyThatWasGivenOutTakesAFile() throws Exception {
        int player = 4711;
        assertFalse(BeyondEditorFiles.store("0".repeat(32), new byte[] {1}));

        var first = open(player);
        assertTrue(BeyondEditorFiles.file(first).isEmpty());
        assertTrue(BeyondEditorFiles.store(first, new byte[] {1, 2}));
        assertArrayEquals(new byte[] {1, 2}, BeyondEditorFiles.file(first).orElseThrow());

        var second = open(player);
        assertNotEquals(first, second);
        assertEquals(second, BeyondEditorFiles.key(player, Kind.TRIAL));
        assertFalse(BeyondEditorFiles.store(first, new byte[] {1}), "the key before is void");

        assertTrue(BeyondEditorFiles.store(second, new byte[] {0x32, 0, 0x3a, 0, 0x42, 1, 7}));
        assertTrue(BeyondEditorTrial.prepare(player));
        var level = _BeyondLevelPlayFile.parseFrom(BeyondEditorFiles.file(second).orElseThrow());
        assertEquals(BeyondEditorTrial.level(player).guid(), level.getGuid());
        assertTrue(BeyondEditorTrial.isTrial(level.getGuid()));
        assertEquals(1, level.getClientLevel().size());
        assertEquals(2, level.getUnknownFields().asMap().size(), "the other parts stay");
        assertTrue(BeyondEditorFiles.store(second, new byte[] {1}));
        assertFalse(BeyondEditorTrial.prepare(player), "not a level");

        BeyondEditorFiles.close(player);
        assertFalse(BeyondEditorFiles.store(second, new byte[] {1}));
    }
}
