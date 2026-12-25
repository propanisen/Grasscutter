package emu.grasscutter.game.fishing;

import dev.morphia.annotations.Entity;
import java.util.ArrayList;
import java.util.List;

/** When a player caught fish at one fishing spot, in epoch seconds. */
@Entity
public class FishPoolRecord {
    /** A caught fish is back after three days. */
    static final int RESPAWN_SECONDS = 72 * 3600;

    private List<Integer> caughtAt = new ArrayList<>();

    /** Fish still missing at this time; forgets those that are back. */
    public synchronized int missing(int now) {
        this.caughtAt.removeIf(time -> now - time >= RESPAWN_SECONDS);
        return this.caughtAt.size();
    }

    public synchronized void add(int now) {
        this.caughtAt.add(now);
    }

    public synchronized int since(int time) {
        return (int) this.caughtAt.stream().filter(t -> t >= time).count();
    }
}
