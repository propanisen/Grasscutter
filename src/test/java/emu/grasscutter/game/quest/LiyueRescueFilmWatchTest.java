package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LiyueRescueFilmWatchTest {
    private static final long END = LiyueRescueFilmWatch.SETTLE_MS;

    @Test
    void endsAfterTheWaitWhenThePlayerStandsStill() {
        var watch = new LiyueRescueFilmWatch();
        assertFalse(watch.ended(true, 80, 1));
        assertFalse(watch.ended(true, 0, 1000));
        assertFalse(watch.ended(true, 0, 999 + END));
        assertTrue(watch.ended(true, 0, 1000 + END));
    }

    @Test
    void endsAsSoonAsThePlayerWalksOff() {
        var watch = new LiyueRescueFilmWatch();
        assertFalse(watch.ended(true, 80, 1));
        assertFalse(watch.ended(true, 0, 1000));
        assertFalse(watch.ended(true, 0.5, 2000));
        assertTrue(watch.ended(true, 2, 3000));
    }

    @Test
    void ignoresAPlayerWhoWasThereFromTheStart() {
        var watch = new LiyueRescueFilmWatch();
        for (long t = 1; t < 10 * END; t += 1000) assertFalse(watch.ended(true, 0, t));
    }

    @Test
    void startsOverWhenTheStepNoLongerRuns() {
        var watch = new LiyueRescueFilmWatch();
        watch.ended(true, 80, 1);
        watch.ended(true, 0, 1000);
        assertFalse(watch.ended(false, 0, 2000));
        assertFalse(watch.ended(true, 0, 1000 + END));
        assertFalse(watch.ended(true, 0, 1000 + 3 * END));
    }
}
