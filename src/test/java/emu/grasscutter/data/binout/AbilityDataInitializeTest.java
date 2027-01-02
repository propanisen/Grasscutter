package emu.grasscutter.data.binout;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

final class AbilityDataInitializeTest {
    private static final int THREADS = 8;
    private static final int ROUNDS = 3000;

    @Test
    void nobodySeesHalfPreparedData() throws Exception {
        var unprepared = new AtomicInteger();
        var threads = Executors.newFixedThreadPool(THREADS);
        try {
            for (int round = 0; round < ROUNDS; round++) {
                var data = new AbilityData();
                var start = new CyclicBarrier(THREADS);
                var running = new ArrayList<Future<?>>();
                for (int i = 0; i < THREADS; i++)
                    running.add(
                            threads.submit(
                                    () -> {
                                        start.await();
                                        data.initialize();
                                        if (data.modifiers == null) unprepared.incrementAndGet();
                                        return null;
                                    }));
                for (var thread : running) thread.get(10, TimeUnit.SECONDS);
            }
        } finally {
            threads.shutdownNow();
        }

        assertEquals(0, unprepared.get());
    }
}
