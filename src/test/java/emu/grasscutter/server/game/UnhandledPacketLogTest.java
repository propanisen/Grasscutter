package emu.grasscutter.server.game;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;

final class UnhandledPacketLogTest {
    private static final Instant TIME = Instant.parse("2026-12-10T21:40:00.123Z");

    @Test
    void lineNamesPlayerSceneOpcodeAndBytes() {
        assertEquals(
                "2026-12-10T21:40:00Z uid=2 scene=20023 opcode=21369 (WorldPlayerReviveReq) len=3 hex=0a0102",
                UnhandledPacketLog.line(TIME, 2, 20023, 21369, "WorldPlayerReviveReq", new byte[] {10, 1, 2}));
    }

    @Test
    void unknownNameAndEmptyPayload() {
        assertEquals(
                "2026-12-10T21:40:00Z uid=0 scene=0 opcode=99 (unknown) len=0",
                UnhandledPacketLog.line(TIME, 0, 0, 99, "", null));
    }

    @Test
    void longPayloadIsCut() {
        String line = UnhandledPacketLog.line(TIME, 2, 3, 1, "X", new byte[200]);
        assertTrue(line.contains(" len=200 hex=" + "00".repeat(128) + "…"), line);
    }
}
