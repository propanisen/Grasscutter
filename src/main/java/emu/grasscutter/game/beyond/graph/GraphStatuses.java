package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.game.beyond.graph.GraphValues.Reference;
import emu.grasscutter.net.proto.BeyondGraph.*;
import java.util.*;

/** The rules by which unit statuses come, pile up, push each other away and end. */
final class GraphStatuses {
    record Added(int result, int slot) {}

    private static final int FAILED = 1500, YIELDED = 1501, TOO_MANY = 1502, NO_STACK = 1503;
    private static final int NEW = 1504, STACKED = 1505;
    private static final int REPLACED = 1506, TIME_IS_UP = 1507, DISPELLED = 1508;
    /** Takes one stack from the status that loses its next one first; everything else takes all. */
    private static final int ONE_STACK = 1541;

    private static final int NOTHING = 0, LEAST_TIME = 1, OLDEST_UPDATE = 2;

    private final GraphMachine machine;
    private final Map<Reference, _GraphStatus> kinds = new HashMap<>();
    private int lastSlot;

    GraphStatuses(GraphMachine machine, List<_GraphConfig> configs) {
        this.machine = machine;
        for (var config : configs)
            if (config.getData().hasStatus())
                this.kinds.put(new Reference(1, config.getId()), config.getData().getStatus());
    }

    static List<GraphStatus> of(GraphEntity entity, Reference kind) {
        return entity.getStatuses().stream().filter(status -> status.getKind().equals(kind)).toList();
    }

    private static boolean hasAny(GraphEntity entity, List<_GraphReference> kinds) {
        return kinds.stream().anyMatch(kind -> !of(entity, reference(kind)).isEmpty());
    }

    private static Reference reference(_GraphReference kind) {
        return new Reference(kind.getCategory(), kind.getId());
    }

    /** Those an entity has from the start come from the level. */
    void begin(GraphEntity entity) {
        for (var start : entity.firstStatuses())
            this.add(this.machine.level(), entity, reference(start.getKind()), start.getCount());
    }

    Added add(GraphEntity applier, GraphEntity target, Reference kind, int stacks) {
        var config = this.kinds.get(kind);
        if (config == null || applier == null || target == null || !target.isOnField() || stacks <= 0)
            return new Added(FAILED, 0);
        if (hasAny(target, config.getYieldListList())) return new Added(YIELDED, 0);
        long now = this.machine.now();
        var same = of(target, kind);
        var old =
                same.stream()
                        .filter(status -> config.getSharesAppliers() || status.getApplier() == applier)
                        .findFirst();
        if (old.isPresent()) {
            int before = old.get().getStacks().size();
            if (!old.get().stack(stacks, applier, now)) return new Added(NO_STACK, 0);
            this.changed(old.get(), before);
            return new Added(STACKED, old.get().getSlot());
        }
        if (config.getMaxSlots() > 0 && same.size() >= config.getMaxSlots()) {
            if (config.getStrategy() == NOTHING) return new Added(TOO_MANY, 0);
            Comparator<GraphStatus> first =
                    switch (config.getStrategy()) {
                        case LEAST_TIME -> Comparator.comparing(status -> status.remaining(now));
                        case OLDEST_UPDATE -> Comparator.comparing(GraphStatus::getUpdated);
                        default -> Comparator.comparing(GraphStatus::getBegin);
                    };
            this.end(same.stream().min(first).orElseThrow(), REPLACED, applier);
        }
        for (var other : config.getReplaceListList())
            of(target, reference(other)).forEach(status -> this.end(status, REPLACED, applier));
        var status = new GraphStatus(++this.lastSlot, target, kind, config, applier, now);
        status.stack(stacks, applier, now);
        target.getStatuses().add(status);
        if (config.hasGraph()) this.machine.mount(target, config.getGraph(), List.of());
        this.machine.host.statusChanged(status, GraphHost.StatusChange.ADDED);
        this.raiseChange(status, 0);
        return new Added(NEW, status.getSlot());
    }

    void remove(GraphEntity entity, Reference kind, int method, int reason, GraphEntity remover) {
        int why = reason == 0 ? DISPELLED : reason;
        var statuses = of(entity, kind);
        if (method != ONE_STACK) {
            statuses.forEach(status -> this.end(status, why, remover));
            return;
        }
        long now = this.machine.now();
        statuses.stream()
                .min(
                        Comparator.comparing(GraphStatus::isInfinite)
                                .thenComparing(status -> status.untilNext(now)))
                .ifPresent(
                        status -> {
                            int before = status.getStacks().size();
                            if (before <= 1) {
                                this.end(status, why, remover);
                                return;
                            }
                            status.takeStack();
                            this.changed(status, before);
                        });
    }

    void tick(GraphEntity entity) {
        for (var status : List.copyOf(entity.getStatuses())) {
            int before = status.getStacks().size();
            if (!status.expire(this.machine.now())) continue;
            if (status.getStacks().isEmpty()) this.end(status, TIME_IS_UP, null);
            else this.changed(status, before);
        }
    }

    private void changed(GraphStatus status, int before) {
        this.machine.host.statusChanged(status, GraphHost.StatusChange.CHANGED);
        this.raiseChange(status, before);
    }

    private void raiseChange(GraphStatus status, int before) {
        var entity = status.getEntity();
        this.machine.raise(
                entity,
                "WhenUnitStatusChanges",
                entity,
                entity.getGuid(),
                status.getKind(),
                status.getApplier(),
                status.isInfinite(),
                status.remaining(this.machine.now()),
                status.getStacks().size(),
                before,
                status.getSlot());
    }

    private void end(GraphStatus status, int reason, GraphEntity remover) {
        var entity = status.getEntity();
        if (!entity.getStatuses().remove(status)) return;
        this.machine.host.statusChanged(status, GraphHost.StatusChange.ENDED);
        this.machine.raise(
                entity,
                "WhenUnitStatusEnds",
                entity,
                entity.getGuid(),
                status.getKind(),
                status.getApplier(),
                status.isInfinite(),
                status.remaining(this.machine.now()),
                status.getStacks().size(),
                remover,
                reason,
                status.getSlot());
        // Its logic still hears about the end
        this.machine.raise(entity, GraphMachine.UNMOUNT);
    }

    /** The graphs that belong to the statuses an entity has. */
    Set<Integer> graphs(GraphEntity entity) {
        var graphs = new HashSet<Integer>();
        for (var status : entity.getStatuses())
            graphs.add(this.kinds.get(status.getKind()).getGraph().getId());
        return graphs;
    }

    boolean isStatusGraph(int graph) {
        return this.kinds.values().stream()
                .anyMatch(kind -> kind.hasGraph() && kind.getGraph().getId() == graph);
    }
}
