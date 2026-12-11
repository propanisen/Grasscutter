package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Every quest step that starts, finishes or fails, in {@code logs/quest-trace.log}.
 *
 * <p>The database keeps only the state at the last save, and leaving a dungeon rewinds the steps
 * made inside it. This file keeps the order in which steps really happened, so a story that stops
 * can be followed back to the last step that moved.
 */
public final class QuestTraceLog {
    static final Path FILE = Path.of("logs", "quest-trace.log");

    private QuestTraceLog() {}

    static void started(GameQuest quest) {
        note("start", quest);
    }

    static void finished(GameQuest quest) {
        note("finish", quest);
    }

    static void failed(GameQuest quest) {
        note("fail", quest);
    }

    private static void note(String event, GameQuest quest) {
        if (quest == null || quest.getOwner() == null) return;
        String text =
                line(
                        Instant.now(),
                        quest.getOwner().getUid(),
                        event,
                        quest.getMainQuestId(),
                        quest.getSubQuestId());
        synchronized (QuestTraceLog.class) {
            try {
                Files.createDirectories(FILE.getParent());
                Files.writeString(
                        FILE,
                        text + "\n",
                        StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE,
                        StandardOpenOption.APPEND);
            } catch (IOException e) {
                Grasscutter.getLogger().debug("Cannot write {}: {}", FILE, e.toString());
            }
        }
    }

    /** One log line: time, player, event, main quest and step. */
    static String line(Instant time, int uid, String event, int mainId, int subId) {
        return time.truncatedTo(ChronoUnit.SECONDS)
                + " uid=" + uid
                + " " + event
                + " main=" + mainId
                + " sub=" + subId;
    }
}
