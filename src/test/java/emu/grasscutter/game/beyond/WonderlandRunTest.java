package emu.grasscutter.game.beyond;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.beyond.WonderlandRun.Step;
import emu.grasscutter.game.world.Position;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WonderlandRunTest {
    private static final String FILE =
            """
            {"guid": 5, "version": 1, "name": "Test", "fallHeight": 90,
             "start": {"pos": [0, 100, 0]},
             "objects": [{"id": 1, "pos": [0, 99, 0]}],
             "checkpoints": [{"pos": [0, 100, 20]}, {"pos": [0, 100, 40], "radius": 5}]}
            """;

    @Test
    void theClockRunsFromTheStartToTheFinish(@TempDir Path folder) throws Exception {
        var run = new WonderlandRun(level(folder), null);
        assertEquals(Step.NOTHING, run.move(new Position(0, 100, 1), 1000));
        assertEquals(0, run.time(5000));
        assertEquals(Step.STARTED, run.move(new Position(0, 100, 5), 6000));
        // The second checkpoint does not count before the first.
        assertEquals(Step.NOTHING, run.move(new Position(0, 100, 40), 7000));
        assertEquals(Step.CHECKPOINT, run.move(new Position(0, 100, 18), 8000));
        assertEquals(Step.FELL, run.move(new Position(0, 80, 30), 9000));
        assertEquals(20, run.respawn().place().getZ());
        assertEquals(Step.FINISHED, run.move(new Position(0, 100, 36), 16000));
        assertEquals(10000, run.time(99000));
    }

    @Test
    void aFallAtTheStartOrAfterTheFinishBeginsAnew(@TempDir Path folder) throws Exception {
        var run = new WonderlandRun(level(folder), null);
        run.move(new Position(0, 100, 5), 1000);
        assertEquals(Step.FELL, run.move(new Position(0, 80, 5), 2000));
        assertEquals(0, run.time(3000));
        run.move(new Position(0, 100, 5), 4000);
        run.move(new Position(0, 100, 20), 5000);
        assertEquals(Step.FINISHED, run.move(new Position(0, 100, 40), 6000));
        assertEquals(Step.FELL, run.move(new Position(0, 80, 40), 7000));
        assertEquals(0, run.respawn().place().getZ());
        assertEquals(Step.STARTED, run.move(new Position(0, 100, 5), 8000));
    }

    @Test
    void theFinishWaitsForTreasuresAndEnemies(@TempDir Path folder) throws Exception {
        var run =
                run(
                        folder,
                        """
                        , "treasures": [{"pos": [0, 101, 10]}],
                        "enemies": [{"id": 1, "level": 1, "pos": [0, 100, 0], "wave": 2},
                                    {"id": 2, "level": 1, "pos": [0, 100, 0], "wave": 1}]""");
        run.move(new Position(0, 100, 5), 1000);
        assertEquals(2, run.nextWave().get(0).id());
        run.fight(77);
        assertTrue(run.nextWave().isEmpty());
        assertEquals(Step.CHECKPOINT, run.move(new Position(0, 100, 20), 2000));
        assertEquals(Step.NOT_DONE, run.move(new Position(0, 100, 40), 3000));
        assertEquals(Step.NOTHING, run.move(new Position(0, 100, 40), 3000));
        assertEquals("1 treasure and enemies", run.left());
        assertEquals(Step.TREASURE, run.move(new Position(0, 100, 10), 4000));
        assertTrue(run.defeat(77));
        assertEquals(1, run.nextWave().get(0).id());
        run.fight(78);
        assertTrue(run.defeat(78));
        assertEquals(Step.FINISHED, run.move(new Position(0, 100, 40), 5000));
    }

    @Test
    void timeAndDangerEndATry(@TempDir Path folder) throws Exception {
        var run = run(folder, ", \"timeLimit\": 10");
        run.move(new Position(0, 100, 5), 1000);
        assertEquals(Step.CHECKPOINT, run.move(new Position(0, 100, 20), 2000));
        assertEquals(Step.TIME_UP, run.move(new Position(0, 100, 20), 11000));
        assertEquals(0, run.getReached());
        var spikes = FILE.replace("\"pos\": [0, 99, 0]}", "\"pos\": [0, 99, 0]}, {\"id\": 2, \"pos\": [0, 100, 9], \"danger\": 1.5}");
        Files.writeString(folder.resolve("level.json"), spikes);
        run = new WonderlandRun(WonderlandLevels.load(folder).get(5L), null);
        run.move(new Position(0, 100, 5), 1000);
        assertEquals(Step.HURT, run.move(new Position(0, 100, 8), 2000));
    }

    @Test
    void whoHoldsOutWins(@TempDir Path folder) throws Exception {
        var run =
                run(
                        folder,
                        ", \"survive\": true, \"timeLimit\": 10, \"enemies\": ["
                                + "{\"id\": 1, \"level\": 1, \"pos\": [0, 100, 9], \"wave\": 1},"
                                + "{\"id\": 2, \"level\": 1, \"pos\": [0, 100, 9], \"wave\": 2}]");
        run.move(new Position(0, 100, 5), 1000);
        for (int id : new int[] {1, 2, 1}) {
            assertEquals(id, run.nextWave().get(0).id());
            run.fight(70 + id);
            assertTrue(run.defeat(70 + id));
        }
        run.defeated();
        assertEquals(0, run.getStartTime());
        assertEquals(Step.STARTED, run.move(new Position(0, 100, 5), 20000));
        assertEquals(1, run.nextWave().get(0).id());
        run.fight(71);
        assertEquals(Step.NOTHING, run.move(new Position(0, 100, 5), 29000));
        assertEquals(Step.FINISHED, run.move(new Position(0, 100, 5), 30000));
        assertTrue(run.getFighting().isEmpty());
    }

    private static WonderlandRun run(Path folder, String more) throws Exception {
        Files.writeString(
                folder.resolve("level.json"), FILE.stripTrailing().replaceFirst("}$", more + "}"));
        return new WonderlandRun(WonderlandLevels.load(folder).get(5L), null);
    }

    @Test
    void aBrokenFileIsLeftOut(@TempDir Path folder) throws Exception {
        Files.writeString(folder.resolve("good.json"), FILE);
        Files.writeString(folder.resolve("no-objects.json"), "{\"guid\": 6, \"version\": 1}");
        Files.writeString(folder.resolve("no-json.json"), "{");
        assertEquals(java.util.Set.of(5L), WonderlandLevels.load(folder).keySet());
    }

    @Test
    void theClockIsReadable() {
        assertEquals("1:05.3", BeyondLevelSystem.clock(65340));
    }

    private static WonderlandLevel level(Path folder) throws Exception {
        Files.writeString(folder.resolve("level.json"), FILE);
        return WonderlandLevels.load(folder).get(5L);
    }
}
