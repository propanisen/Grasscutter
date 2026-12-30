package emu.grasscutter.game.beyond;

import dev.morphia.annotations.*;
import java.util.*;
import lombok.*;

/** What a server notes about a Wonderland: its builder and the players' best times. */
@Entity(value = "wonderlands", useDiscriminator = false)
public final class WonderlandRecord {
    @Id private long guid;
    /** The player who built it on this server, 0 when the file came from somewhere else. */
    @Getter @Setter private int builder;
    /** Whether the builder lets others copy it. */
    @Getter @Setter private boolean allowCopy;
    /** In milliseconds by player. */
    private Map<String, Long> bestTimes = new HashMap<>();
    private Set<Integer> rewarded = new HashSet<>();

    private WonderlandRecord() {}

    public WonderlandRecord(long guid) {
        this.guid = guid;
    }

    /** Notes a time. Returns the best one so far, 0 when this is the first. */
    public synchronized long add(int uid, long time) {
        if (this.bestTimes == null) this.bestTimes = new HashMap<>();
        var before = this.bestTimes.getOrDefault(String.valueOf(uid), 0L);
        if (before == 0 || time < before) this.bestTimes.put(String.valueOf(uid), time);
        return before;
    }

    /** Notes that the player got the rewards. False when that was done before. */
    public synchronized boolean reward(int uid) {
        if (this.rewarded == null) this.rewarded = new HashSet<>();
        return this.rewarded.add(uid);
    }

    /** The average of the best times, 0 when nobody has finished yet. */
    public synchronized long average() {
        if (this.bestTimes == null) return 0;
        return (long) this.bestTimes.values().stream().mapToLong(Long::longValue).average().orElse(0);
    }
}
