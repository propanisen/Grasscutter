package emu.grasscutter.server.game;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.net.packet.PacketOpcodesUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Requests the client sent that no handler answered, in {@code logs/unhandled-packets.log}.
 *
 * <p>When the game hangs (a mailbox that keeps loading, a revive button that does nothing), the
 * client is usually waiting for an answer to one of these. Each opcode is written once per login
 * so the file stays short; the console is left alone.
 */
public final class UnhandledPacketLog {
    static final Path FILE = Path.of("logs", "unhandled-packets.log");
    private static final int MAX_HEX_BYTES = 128;

    /** Opcodes already written, per session. Sessions are dropped with their last reference. */
    private static final Map<Object, Set<Integer>> seen =
            Collections.synchronizedMap(new WeakHashMap<>());

    private UnhandledPacketLog() {}

    public static void note(GameSession session, int opcode, byte[] payload) {
        var opcodes = seen.computeIfAbsent(session, s -> Collections.synchronizedSet(new HashSet<>()));
        if (!opcodes.add(opcode)) return;
        var player = session.getPlayer();
        String line =
                line(
                        Instant.now(),
                        player != null ? player.getUid() : 0,
                        player != null ? player.getSceneId() : 0,
                        opcode,
                        PacketOpcodesUtils.getOpcodeName(opcode),
                        payload);
        synchronized (UnhandledPacketLog.class) {
            try {
                Files.createDirectories(FILE.getParent());
                Files.writeString(
                        FILE,
                        line + "\n",
                        StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE,
                        StandardOpenOption.APPEND);
            } catch (IOException e) {
                Grasscutter.getLogger().debug("Cannot write {}: {}", FILE, e.toString());
            }
        }
    }

    /** One log line: time, player, scene, opcode with its name, length and the first bytes. */
    static String line(Instant time, int uid, int sceneId, int opcode, String name, byte[] payload) {
        int len = payload == null ? 0 : payload.length;
        var sb = new StringBuilder();
        sb.append(time.truncatedTo(ChronoUnit.SECONDS))
                .append(" uid=").append(uid)
                .append(" scene=").append(sceneId)
                .append(" opcode=").append(opcode)
                .append(" (").append(name == null || name.isEmpty() ? "unknown" : name).append(')')
                .append(" len=").append(len);
        if (len > 0) {
            byte[] head = len > MAX_HEX_BYTES ? Arrays.copyOf(payload, MAX_HEX_BYTES) : payload;
            sb.append(" hex=").append(HexFormat.of().formatHex(head));
            if (len > MAX_HEX_BYTES) sb.append("…");
        }
        return sb.toString();
    }
}
