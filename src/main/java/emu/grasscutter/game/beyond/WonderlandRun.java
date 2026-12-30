package emu.grasscutter.game.beyond;

import emu.grasscutter.game.world.Position;
import java.util.*;
import lombok.Getter;

/** One player's way through a Wonderland: the clock, what is done and where a fall ends. */
@Getter
public final class WonderlandRun {
    /** The clock starts when the player goes this far away from the start. */
    private static final float START_RADIUS = 4;

    public enum Step {
        NOTHING,
        STARTED,
        CHECKPOINT,
        TREASURE,
        /** At the finish, but there are treasures or enemies left. */
        NOT_DONE,
        FINISHED,
        FELL,
        HURT,
        TIME_UP
    }

    /** Where the player was before the Wonderland. */
    public record Origin(int sceneId, Position position, Position rotation) {}

    private final WonderlandLevel level;
    private final Origin origin;
    private final Set<Integer> collected = new HashSet<>();
    /** The entity ids of the enemies that are still there. */
    private final Set<Integer> fighting = new HashSet<>();

    private int wave;
    private int reached;
    private long startTime;
    private long finishTime;
    private boolean atFinish;

    public WonderlandRun(WonderlandLevel level, Origin origin) {
        this.level = level;
        this.origin = origin;
    }

    /** The player is here now. */
    public synchronized Step move(Position position, long now) {
        if (position.getY() < this.level.fallHeight()) {
            // After the finish a fall leads back to the start, for another try.
            if (this.finishTime > 0 || this.level.survive() || !this.hasProgress()) this.reset();
            return Step.FELL;
        }
        if (this.finishTime > 0) return Step.NOTHING;
        if (this.startTime == 0) {
            if (position.computeDistance(this.level.start().place()) <= START_RADIUS)
                return Step.NOTHING;
            this.startTime = now;
            return Step.STARTED;
        }
        if (this.level.timeLimit() > 0 && this.time(now) >= this.level.timeLimit() * 1000L) {
            if (this.level.survive()) return this.finish(now);
            this.reset();
            return Step.TIME_UP;
        }
        if (this.level.objects().stream().anyMatch(object -> object.isDangerousAt(position))) {
            if (this.level.survive()) this.reset();
            return Step.HURT;
        }
        var coins = this.level.coins();
        for (int i = 0; i < coins.size(); i++)
            if (coins.get(i).isReachedFrom(position) && this.collected.add(i))
                return this.isFinished(position) ? this.finish(now) : Step.TREASURE;
        var way = this.level.way();
        boolean arrived = this.reached < way.size() && way.get(this.reached).contains(position);
        boolean last = this.reached == way.size() - 1;
        if (last && arrived && (this.level.survive() || !this.isDone())) {
            if (this.atFinish) return Step.NOTHING;
            this.atFinish = true;
            return Step.NOT_DONE;
        }
        this.atFinish = arrived && last;
        if (this.isFinished(position)) return this.finish(now);
        if (!arrived) return Step.NOTHING;
        this.reached++;
        return Step.CHECKPOINT;
    }

    /** All treasures and enemies are done, and the player is at the last checkpoint if there is one. */
    private boolean isFinished(Position position) {
        var way = this.level.way();
        if (this.level.survive() || !this.isDone()) return false;
        if (way.isEmpty()) return this.level.hasFinish();
        return this.reached == way.size() - 1 && way.get(this.reached).contains(position);
    }

    private Step finish(long now) {
        this.reached = this.level.way().size();
        this.finishTime = now;
        this.fighting.clear();
        return Step.FINISHED;
    }

    /** The logic of the level has ended the game. Gives the time it took. */
    synchronized long finishNow(long now) {
        if (this.startTime == 0) this.startTime = now;
        if (this.finishTime == 0) this.finish(now);
        return this.time(now);
    }

    private boolean isDone() {
        return this.collected.size() == this.level.coins().size() && this.enemiesDone();
    }

    private boolean enemiesDone() {
        return this.fighting.isEmpty() && this.level.wave(this.wave + 1).isEmpty();
    }

    /** What is still to do before the finish counts. */
    public synchronized String left() {
        var parts = new ArrayList<String>();
        int coins = this.level.coins().size() - this.collected.size();
        if (coins > 0) parts.add(coins + (coins == 1 ? " treasure" : " treasures"));
        if (!this.level.survive() && !this.enemiesDone()) parts.add("enemies");
        return parts.isEmpty() ? "hold out" : String.join(" and ", parts);
    }

    /** The whole team is defeated. The time to hold out begins anew. */
    synchronized void defeated() {
        if (this.level.survive()) this.reset();
    }

    /** The enemies of the next wave, when nobody of the last one is left. */
    synchronized List<WonderlandLevel.Enemy> nextWave() {
        if (!this.fighting.isEmpty()) return List.of();
        // Who has to hold out gets the first wave again after the last one.
        int count = this.level.waves();
        int number = this.level.survive() && count > 0 ? this.wave % count + 1 : this.wave + 1;
        var next = this.level.wave(number);
        if (!next.isEmpty()) this.wave++;
        return next;
    }

    synchronized void fight(int entityId) {
        this.fighting.add(entityId);
    }

    /** True when the entity was one of the enemies. */
    synchronized boolean defeat(int entityId) {
        return this.fighting.remove(entityId);
    }

    private boolean hasProgress() {
        return this.reached > 0 || !this.collected.isEmpty() || this.wave > 1;
    }

    private void reset() {
        this.reached = this.wave = 0;
        this.startTime = this.finishTime = 0;
        this.atFinish = false;
        this.collected.clear();
        this.fighting.clear();
    }

    /** Where a fall ends: the last checkpoint, or the start. */
    public synchronized WonderlandLevel.Point respawn() {
        return this.reached == 0 ? this.level.start() : this.level.way().get(this.reached - 1);
    }

    /** The time since the start, or of the whole way after the finish. */
    public synchronized long time(long now) {
        if (this.startTime == 0) return 0;
        return (this.finishTime > 0 ? this.finishTime : now) - this.startTime;
    }
}
