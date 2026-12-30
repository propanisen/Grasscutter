package emu.grasscutter.game.beyond.graph;

import static emu.grasscutter.game.beyond.graph.GraphEntityNodes.on;
import static emu.grasscutter.game.beyond.graph.GraphNodes.act;
import static emu.grasscutter.game.beyond.graph.GraphNodes.value;

import java.util.ArrayList;

/** Unit statuses. */
final class GraphStatusNodes {
    private GraphStatusNodes() {}

    static void register() {
        act(
                "AddUnitStatus",
                c -> {
                    var added = c.machine.statuses.add(c.entity(0), c.entity(1), c.ref(2), c.integer(3));
                    c.set(0, added.result());
                    c.set(1, added.slot());
                });
        on(
                "RemoveUnitStatus",
                (c, entity) ->
                        c.machine.statuses.remove(
                                entity, c.ref(1), c.integer(2), c.integer(3), c.entity(4)));
        value(
                "QueryIfEntHasUnitStatus",
                c -> c.entity(0) != null && !GraphStatuses.of(c.entity(0), c.ref(1)).isEmpty());
        value(
                "QueryUnitStatusStacksBySlotID",
                c -> {
                    var status = slot(c);
                    return status == null ? 0 : status.getStacks().size();
                });
        value(
                "QueryUnitStatusApplierBySlotID",
                c -> {
                    var status = slot(c);
                    return status == null ? null : status.getApplier();
                });
        value(
                "QueryUnitStatusSlotIDList",
                c ->
                        c.entity(0) == null
                                ? new ArrayList<Object>()
                                : new ArrayList<Object>(
                                        GraphStatuses.of(c.entity(0), c.ref(1)).stream()
                                                .map(GraphStatus::getSlot)
                                                .toList()));
    }

    private static GraphStatus slot(GraphCall c) {
        if (c.entity(0) == null) return null;
        int slot = c.integer(2);
        return GraphStatuses.of(c.entity(0), c.ref(1)).stream()
                .filter(status -> status.getSlot() == slot)
                .findFirst()
                .orElse(null);
    }
}
