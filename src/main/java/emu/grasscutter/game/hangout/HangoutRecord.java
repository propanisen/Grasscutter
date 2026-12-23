package emu.grasscutter.game.hangout;

import dev.morphia.annotations.Entity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a player did in one Hangout Event chapter. {@link HangoutManager} never changes a record in
 * place: it changes a copy and puts that in, so a save running at the same time reads a whole one.
 */
@Entity
public class HangoutRecord {
    boolean unlocked;
    boolean viewed;

    /** The steps of this chapter may start: a run was started and not given up. */
    boolean active;

    /** The point being played, 0 when no run is open. */
    int currentPoint;

    int confidence;
    List<Integer> savePoints = new ArrayList<>();
    List<Integer> startedPoints = new ArrayList<>();
    List<Integer> finishedPoints = new ArrayList<>();

    /** Save point of an ending -> how often it was reached. */
    Map<Integer, Integer> endings = new HashMap<>();

    List<Integer> takenRewards = new ArrayList<>();

    /** Point -> how the story stood when it was last started from the point before it. */
    Map<Integer, Snapshot> snapshots = new HashMap<>();

    public HangoutRecord() {}

    HangoutRecord copy() {
        var copy = new HangoutRecord();
        copy.unlocked = unlocked;
        copy.viewed = viewed;
        copy.active = active;
        copy.currentPoint = currentPoint;
        copy.confidence = confidence;
        copy.savePoints = list(savePoints);
        copy.startedPoints = list(startedPoints);
        copy.finishedPoints = list(finishedPoints);
        copy.endings = endings == null ? new HashMap<>() : new HashMap<>(endings);
        copy.takenRewards = list(takenRewards);
        copy.snapshots = snapshots == null ? new HashMap<>() : new HashMap<>(snapshots);
        return copy;
    }

    // An empty list is not saved and comes back as null.
    private static List<Integer> list(List<Integer> saved) {
        return saved == null ? new ArrayList<>() : new ArrayList<>(saved);
    }

    static void add(List<Integer> list, int value) {
        if (!list.contains(value)) list.add(value);
    }

    /** Never changed after it is made. */
    @Entity
    public static class Snapshot {
        int confidence;
        List<Integer> savePoints = new ArrayList<>();
        List<Integer> finishedSteps = new ArrayList<>();
        List<Integer> finishedQuests = new ArrayList<>();

        /** Steps that ran next to the one that opens the point. */
        List<Integer> runningSteps = new ArrayList<>();

        public Snapshot() {}
    }
}
