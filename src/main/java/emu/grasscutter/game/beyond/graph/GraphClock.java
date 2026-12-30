package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.net.proto.BeyondGraph.*;
import lombok.Getter;

/** A global timer that runs on an entity. The interface can show it to the players. */
@Getter
public final class GraphClock {
    static final int COUNTDOWN = 1;

    public static final int RUNNING = 1, PAUSED = 2, STOPPED = 3;

    private final GraphEntity entity;
    private final String name;
    private final boolean countdown;
    private final float duration;
    private final long started;
    /** Seconds that were added or taken away. */
    private float added;

    private long pausedAt;
    private long pausedFor;
    private int status = RUNNING;

    GraphClock(GraphEntity entity, _GraphGlobalTimer timer, long now) {
        this.entity = entity;
        this.name = timer.getName();
        this.countdown = timer.getType() == COUNTDOWN;
        this.duration = timer.getSeconds();
        this.started = now;
    }

    /** What the timer shows, in seconds. */
    float seconds(long now) {
        if (this.status != RUNNING) now = this.pausedAt;
        float gone = (now - this.started - this.pausedFor) / 1000f;
        return Math.max(0, this.countdown ? this.duration + this.added - gone : gone + this.added);
    }

    void add(float seconds, long now) {
        this.added += Math.max(-this.seconds(now), seconds);
    }

    void pause(long now) {
        if (this.status != RUNNING) return;
        this.pausedAt = now;
        this.status = PAUSED;
    }

    void resume(long now) {
        if (this.status != PAUSED) return;
        this.pausedFor += now - this.pausedAt;
        this.status = RUNNING;
    }

    void stop(long now) {
        if (this.status == RUNNING) this.pausedAt = now;
        this.status = STOPPED;
    }

    /**
     * @param sceneTime the time of the scene at this moment, the game counts on from there
     */
    public _GraphClock describe(long now, long sceneTime) {
        long until = this.status == RUNNING ? now : this.pausedAt;
        long pause = sceneTime - (now - until);
        return _GraphClock.newBuilder()
                .setKey(this.name)
                .setName(_GraphHashedName.newBuilder().setText(this.name))
                .setDuration(this.duration)
                .setAdded(this.added)
                .setIsCountdown(this.countdown)
                .setStatus(this.status)
                .setStartTime(Math.max(0, pause - (until - this.started - this.pausedFor)))
                .setPauseTime(this.status == RUNNING ? 0 : pause)
                .build();
    }

    boolean isOver(long now) {
        return this.countdown && this.status == RUNNING && this.seconds(now) <= 0;
    }
}
