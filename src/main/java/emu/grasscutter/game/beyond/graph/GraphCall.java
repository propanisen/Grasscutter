package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.game.beyond.graph.GraphMachine.*;
import emu.grasscutter.game.beyond.graph.GraphValues.*;
import java.util.*;

/** What a node sees while it runs: its inputs, its outputs and the level around it. */
final class GraphCall {
    final GraphMachine machine;
    final Frame frame;
    final Node node;
    private final Map<Integer, Object> outputs = new HashMap<>();

    GraphCall(GraphMachine machine, Frame frame, Node node) {
        this.machine = machine;
        this.frame = frame;
        this.node = node;
    }

    GraphEntity self() {
        return this.frame.instance.entity();
    }

    Object in(int pin) {
        return this.machine.input(this.frame, this.node, pin);
    }

    int integer(int pin) {
        return GraphValues.integer(this.in(pin));
    }

    float decimal(int pin) {
        return GraphValues.decimal(this.in(pin));
    }

    boolean bool(int pin) {
        return GraphValues.bool(this.in(pin));
    }

    String text(int pin) {
        return GraphValues.text(this.in(pin));
    }

    Vec vec(int pin) {
        return GraphValues.vec(this.in(pin));
    }

    Reference ref(int pin) {
        return GraphValues.ref(this.in(pin));
    }

    List<Object> list(int pin) {
        return GraphValues.list(this.in(pin));
    }

    Map<Object, Object> dictionary(int pin) {
        return GraphValues.dictionary(this.in(pin));
    }

    /** The entity at this input, or null when there is none any more. */
    GraphEntity entity(int pin) {
        return GraphValues.entity(this.in(pin));
    }

    void set(int pin, Object value) {
        this.outputs.put(pin, value);
    }

    Object output(int pin) {
        return this.outputs.get(pin);
    }

    /** Runs everything that hangs on this output before it comes back. */
    void flow(int pin) {
        this.machine.follow(this.frame, this.node, pin);
    }
}
