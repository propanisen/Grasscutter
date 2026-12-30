package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.game.beyond.graph.GraphValues.Vec;
import emu.grasscutter.net.proto.BeyondGraph.*;
import java.util.List;
import lombok.Getter;

/** Something that moves or turns an object. An object can have several, which add up. */
@Getter
public final class GraphMotion {
    public enum Kind {
        LINEAR(0),
        ROTATION(1),
        ROUTE(2),
        TO_ROTATION(3),
        TO_POINT(4);

        private final int number;

        Kind(int number) {
            this.number = number;
        }
    }

    private static final long ENDLESS_MILLIS = 86_400_000;

    public static final int RUNNING = 2, PAUSED = 3, STOPPED = 4;

    private final GraphEntity entity;
    private final String name;
    private final Kind kind;
    private final float duration;
    /** Meters or degrees a second. */
    private final Vec velocity;

    private final float turn;
    private final Vec goal;
    private final Vec goalRotation;
    private final GraphPath path;
    private final long started;

    private final Vec startPosition;
    private final Vec startRotation;
    private int status = RUNNING;
    private long pausedAt;
    private long pausedFor;
    /** How many seconds of this motion the entity has already made. */
    private float done;

    /** The points of the path that were reached with the last step. */
    private List<Integer> reached = List.of();

    private GraphMotion(
            GraphEntity entity,
            String name,
            Kind kind,
            float duration,
            Vec velocity,
            float turn,
            Vec goal,
            Vec goalRotation,
            GraphPath path,
            long now) {
        this.entity = entity;
        this.name = name;
        this.kind = kind;
        this.duration = Math.max(0, duration);
        this.velocity = velocity;
        this.turn = turn;
        this.goal = goal;
        this.goalRotation = goalRotation;
        this.path = path;
        this.started = now;
        this.startPosition = entity.getPosition();
        this.startRotation = entity.getRotation();
    }

    static GraphMotion linear(
            GraphEntity entity, String name, float duration, Vec velocity, long now) {
        return new GraphMotion(entity, name, Kind.LINEAR, duration, velocity, 0, null, null, null, now);
    }

    /** Turns around an axis, the speed is in degrees a second. */
    static GraphMotion rotation(
            GraphEntity entity, String name, float duration, float speed, Vec axis, long now) {
        return new GraphMotion(
                entity, name, Kind.ROTATION, duration, axis.normalized(), speed, null, null, null, now);
    }

    static GraphMotion toRotation(
            GraphEntity entity, String name, float duration, Vec rotation, long now) {
        return new GraphMotion(
                entity, name, Kind.TO_ROTATION, duration, Vec.ZERO, 0, null, rotation, null, now);
    }

    /**
     * @param rotation null when the object keeps its rotation
     */
    static GraphMotion toPoint(
            GraphEntity entity, String name, float duration, Vec point, Vec rotation, long now) {
        return new GraphMotion(
                entity, name, Kind.TO_POINT, duration, Vec.ZERO, 0, point, rotation, null, now);
    }

    static GraphMotion along(GraphEntity entity, String name, GraphPath path, long now) {
        return new GraphMotion(
                entity, name, Kind.ROUTE, path.duration(), Vec.ZERO, 0, null, null, path, now);
    }

    /** What has already happened on the path, which the game counts from its start. */
    Vec pathOffset() {
        return this.path == null ? Vec.ZERO : this.path.offset(this.done);
    }

    /** Moves the entity on. True when that was the last part of the way. */
    boolean advance(long now) {
        this.reached = List.of();
        if (this.status != RUNNING) return false;
        float until = Math.min(this.duration, (now - this.started - this.pausedFor) / 1000f);
        float before = this.duration <= 0 ? 0 : this.done / this.duration;
        float after = this.duration <= 0 ? 1 : until / this.duration;
        switch (this.kind) {
            case LINEAR ->
                    this.entity.setPosition(
                            this.entity.getPosition().plus(this.velocity.times(until - this.done)));
            case ROTATION ->
                    this.entity.setRotation(
                            GraphTurn.around(this.velocity, this.turn * (until - this.done))
                                    .times(GraphTurn.of(this.entity.getRotation()))
                                    .angles());
            case TO_POINT -> {
                this.entity.setPosition(
                        this.entity
                                .getPosition()
                                .plus(this.goal.minus(this.startPosition).times(after - before)));
                this.turnTo(after);
            }
            case ROUTE -> {
                this.entity.setPosition(
                        this.entity
                                .getPosition()
                                .plus(this.path.offset(until).minus(this.path.offset(this.done))));
                this.entity.setRotation(this.path.rotation(until));
                this.reached = this.path.reached(this.done, until);
            }
            default -> this.turnTo(after);
        }
        this.done = until;
        if (until < this.duration) return false;
        this.status = STOPPED;
        return true;
    }

    private void turnTo(float part) {
        if (this.goalRotation == null) return;
        this.entity.setRotation(
                part >= 1
                        ? this.goalRotation
                        : GraphTurn.of(this.startRotation)
                                .towards(GraphTurn.of(this.goalRotation), part)
                                .angles());
    }

    /** What is left of it, from where the entity is now. The game carries it on by itself. */
    _GraphMover describe(long sceneTime) {
        float seconds = Math.max(0.001f, this.duration - this.done);
        var rotation = GraphTurn.of(this.entity.getRotation());
        var goal = this.goalRotation == null ? rotation : GraphTurn.of(this.goalRotation);
        var way = goal.times(rotation.back()).axis();
        var info =
                _GraphMover.newBuilder()
                        .setType(this.kind.number)
                        .setName(this.name)
                        .setKey(_GraphHashedName.newBuilder().setText(this.name))
                        .setStatus(this.status)
                        .setStartTime(sceneTime)
                        .setDuration((long) (seconds * 1000));
        switch (this.kind) {
            case LINEAR ->
                    info.setStraight(
                            _GraphStraight.newBuilder()
                                    .setVelocity(GraphValues.vector(this.velocity)));
            case ROTATION ->
                    info.setRotate(
                            _GraphRotate.newBuilder()
                                    .setAxis(GraphValues.vector(this.velocity))
                                    .setSpeed(this.turn)
                                    .setRotation(rotation.describe()));
            case TO_ROTATION ->
                    info.setRotate(
                            _GraphRotate.newBuilder()
                                    .setAxis(GraphValues.vector(way.normalized()))
                                    .setSpeed(way.length() / seconds)
                                    .setRotation(goal.describe()));
            case TO_POINT ->
                    info.setToPoint(
                            _GraphToPoint.newBuilder()
                                    .setVelocity(
                                            GraphValues.vector(
                                                    this.goal
                                                            .minus(this.startPosition)
                                                            .times(1 / Math.max(0.001f, this.duration))))
                                    .setAxis(GraphValues.vector(way.normalized()))
                                    .setSpeed(way.length() / seconds)
                                    .setRotation(goal.describe()));
            case ROUTE ->
                    info.setStartTime(Math.max(0, sceneTime - (long) (this.done * 1000)))
                            .setDuration(
                                    this.path.isEndless()
                                            ? ENDLESS_MILLIS
                                            : (long) (this.duration * 1000))
                            .setOnPath(
                                    _GraphOnPath.newBuilder()
                                            .setRotation(GraphTurn.of(this.startRotation).describe())
                                            .setPath(
                                                    _GraphPathKind.newBuilder()
                                                            .setPath(this.path.id())));
        }
        return info.build();
    }

    void stop() {
        this.status = STOPPED;
    }

    void pause(long now) {
        if (this.status != RUNNING) return;
        this.advance(now);
        if (this.status != RUNNING) return;
        this.pausedAt = now;
        this.status = PAUSED;
    }

    void resume(long now) {
        if (this.status != PAUSED) return;
        this.pausedFor += now - this.pausedAt;
        this.status = RUNNING;
    }
}
