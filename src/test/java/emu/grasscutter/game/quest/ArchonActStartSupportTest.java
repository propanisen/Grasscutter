package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

class ArchonActStartSupportTest {
    private static ArchonActStartSupport.Rule rule(int chapter, int head, int rank, int... after) {
        var r = new ArchonActStartSupport.Rule();
        r.chapter = chapter;
        r.head = head;
        r.rank = rank;
        r.after = after;
        return r;
    }

    @Test
    void rulesFileLoads() {
        var rules = ArchonActStartSupport.read();
        assertEquals(23, rules.size());
        var heads = rules.stream().map(r -> r.head).toList();
        assertEquals(
                List.of(
                        8009, 3029, 4004, 4000, 4011, 8019, 5000, 8016, 6004, 6000, 6012, 6025,
                        6024, 6003, 3034, 7011, 7015, 7005, 7018, 7030, 7023, 7033, 7035),
                heads);
        for (var r : rules) {
            assertTrue(r.after.length > 0, "chapter " + r.chapter + " has no prerequisite");
            assertNotNull(r.source);
        }
    }

    @Test
    void startsOnlyWhenEveryPrerequisiteIsFinished() {
        var rules = List.of(rule(1307, 3029, 40, 1305, 2031));
        Set<Integer> done = new HashSet<>(Set.of(1305));
        assertEquals(
                List.of(),
                ArchonActStartSupport.headsToStart(rules, done::contains, 45, h -> false));
        done.add(2031);
        assertEquals(
                List.of(3029),
                ArchonActStartSupport.headsToStart(rules, done::contains, 45, h -> false));
    }

    @Test
    void waitsForAdventureRank() {
        var rules = List.of(rule(1308, 8009, 35, 1305));
        assertEquals(
                List.of(), ArchonActStartSupport.headsToStart(rules, c -> true, 34, h -> false));
        assertEquals(
                List.of(8009),
                ArchonActStartSupport.headsToStart(rules, c -> c == 1305, 35, h -> false));
    }

    @Test
    void skipsStartedOrFinishedActs() {
        var rules = List.of(rule(1401, 4004, 40, 1308));
        assertEquals(
                List.of(),
                ArchonActStartSupport.headsToStart(rules, c -> c == 1308, 50, h -> true));
        assertEquals(
                List.of(), ArchonActStartSupport.headsToStart(rules, c -> true, 50, h -> false));
    }

    @Test
    void traceLineFormat() {
        assertEquals(
                "2026-12-10T12:00:00Z uid=5 finish main=3026 sub=302617",
                QuestTraceLog.line(
                        Instant.parse("2026-12-10T12:00:00.789Z"), 5, "finish", 3026, 302617));
    }
}
