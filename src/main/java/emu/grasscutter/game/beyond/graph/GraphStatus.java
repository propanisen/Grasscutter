package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.game.beyond.graph.GraphValues.Reference;
import emu.grasscutter.net.proto.BeyondGraph.*;
import java.util.*;
import lombok.*;

/** A unit status that an entity has at the moment, in a slot of its own. */
@Getter
public final class GraphStatus {
    private final int slot;
    private final GraphEntity entity;
    private final Reference kind;
    @Getter(AccessLevel.NONE)
    private final _GraphStatus config;
    private GraphEntity applier;
    /** When each stack began, the oldest one first. */
    private final Deque<Long> stacks = new ArrayDeque<>();

    private final long begin;
    private long updated;
    /** When all stacks are over. Only counts when they share the time. */
    private long end;

    GraphStatus(int slot, GraphEntity entity, Reference kind, _GraphStatus config, GraphEntity applier, long now) {
        this.slot = slot;
        this.entity = entity;
        this.kind = kind;
        this.config = config;
        this.applier = applier;
        this.begin = this.updated = now;
        this.end = now + millis(config.getDuration());
    }

    private static long millis(float seconds) {
        return (long) (seconds * 1000);
    }

    public boolean isInfinite() {
        return this.config.getIsInfinite();
    }

    /** False when nothing about it has changed. */
    boolean stack(int count, GraphEntity by, long now) {
        int free = Math.max(1, this.config.getMaxStacks()) - this.stacks.size();
        boolean isNew = this.stacks.isEmpty();
        if (free <= 0 && !this.config.getReplacesStacks()) return false;
        int added = this.config.getReplacesStacks() ? count : Math.min(free, count);
        for (int i = 0; i < Math.min(added, Math.max(1, this.config.getMaxStacks())); i++) {
            if (free-- <= 0) this.stacks.pollFirst();
            this.stacks.addLast(now);
        }
        this.updated = now;
        if (isNew) return true;
        if (this.config.getRecordsApplier()) this.applier = by;
        if (this.config.getSharesDuration()) {
            this.end += millis(this.config.getAddedDuration());
            if (this.config.getHasMaxDuration())
                this.end = Math.min(this.end, now + millis(this.config.getMaxDuration()));
        }
        return true;
    }

    void takeStack() {
        this.stacks.pollFirst();
    }

    /** Takes away the stacks whose time is over. */
    boolean expire(long now) {
        if (this.isInfinite()) return false;
        int before = this.stacks.size();
        if (this.config.getSharesDuration()) {
            if (now >= this.end) this.stacks.clear();
        } else this.stacks.removeIf(began -> now >= began + millis(this.config.getDuration()));
        return this.stacks.size() != before;
    }

    /** Seconds until the last stack is gone. */
    public float remaining(long now) {
        return this.until(this.stacks.isEmpty() ? this.begin : this.stacks.peekLast(), now);
    }

    /** Seconds until the first stack is gone. */
    float untilNext(long now) {
        return this.until(this.stacks.isEmpty() ? this.begin : this.stacks.peekFirst(), now);
    }

    private float until(long began, long now) {
        if (this.isInfinite()) return 0;
        long end = this.config.getSharesDuration() ? this.end : began + millis(this.config.getDuration());
        return Math.max(0, end - now) / 1000f;
    }

    public _GraphStatusInfo describe(long now, long sceneTime) {
        var info =
                _GraphStatusInfo.newBuilder()
                        .setSlotId(this.slot)
                        .setKind(
                                _GraphReference.newBuilder()
                                        .setCategory(this.kind.category())
                                        .setId(this.kind.id()))
                        .setApplierEntityId(this.applier == null ? 0 : this.applier.getEntityId())
                        .setStacks(this.stacks.size())
                        .setDuration(this.isInfinite() ? 0 : (this.end - this.begin) / 1000f)
                        .setIsInfinite(this.isInfinite())
                        .setStartTime(sceneTime - (now - this.begin));
        for (long began : this.stacks)
            info.addStackList(_GraphStatusStack.newBuilder().setStartTime(sceneTime - (now - began)));
        return info.build();
    }
}
