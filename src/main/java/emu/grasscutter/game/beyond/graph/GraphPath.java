package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.game.beyond.graph.GraphValues.Vec;
import emu.grasscutter.net.proto.BeyondGraph.*;
import java.util.*;

/** A path of a level. Its points lie relative to where the object starts, their rotations do not. */
final class GraphPath {
    private static final int CURVE = 901;
    private static final int THERE_AND_BACK = 1001, LOOP = 1002;

    private final _GraphPath path;
    /** The first point is the start itself. */
    private final List<_GraphPathPoint> points;
    /** When each point is reached, in seconds. */
    private final float[] arrivals;

    GraphPath(_GraphPath path) {
        this.path = path;
        this.points = path.getPointListList();
        this.arrivals = new float[this.points.size()];
        for (int i = 1; i < this.arrivals.length; i++)
            this.arrivals[i] = this.arrivals[i - 1] + Math.max(0, this.points.get(i).getSeconds());
    }

    int id() {
        return this.path.getId();
    }

    int size() {
        return this.points.size();
    }

    _GraphPathPoint point(int id) {
        for (var point : this.points) if (point.getId() == id) return point;
        return null;
    }

    /** One time from the start to the end. */
    private float length() {
        return this.arrivals.length == 0 ? 0 : this.arrivals[this.arrivals.length - 1];
    }

    boolean isEndless() {
        return this.length() > 0
                && (this.path.getType() == THERE_AND_BACK || this.path.getType() == LOOP);
    }

    float duration() {
        return this.isEndless() ? Float.POSITIVE_INFINITY : this.length();
    }

    private float within(float seconds) {
        float length = this.length();
        if (!this.isEndless()) return Math.min(length, seconds);
        if (this.path.getType() == LOOP) return seconds % length;
        float place = seconds % (2 * length);
        return place > length ? 2 * length - place : place;
    }

    private int next(float place) {
        int i = 1;
        while (i < this.arrivals.length - 1 && this.arrivals[i] < place) i++;
        return i;
    }

    private float part(int next, float place) {
        float step = this.arrivals[next] - this.arrivals[next - 1];
        return step <= 0 ? 1 : (place - this.arrivals[next - 1]) / step;
    }

    /** How far it is from the start by then. */
    Vec offset(float seconds) {
        if (this.points.size() < 2) return Vec.ZERO;
        float place = this.within(seconds);
        int next = this.next(place);
        float t = this.part(next, place);
        var from = GraphValues.vector(this.points.get(next - 1).getPosition());
        var to = GraphValues.vector(this.points.get(next).getPosition());
        if (this.points.get(next).getType() != CURVE) return from.plus(to.minus(from).times(t));
        var leave = GraphValues.vector(this.points.get(next - 1).getLeave());
        var arrive = GraphValues.vector(this.points.get(next).getArrive());
        float s = 1 - t;
        return from.times(s * s * s)
                .plus(leave.times(3 * s * s * t))
                .plus(arrive.times(3 * s * t * t))
                .plus(to.times(t * t * t));
    }

    Vec rotation(float seconds) {
        if (this.points.size() < 2) return Vec.ZERO;
        float place = this.within(seconds);
        int next = this.next(place);
        return GraphTurn.of(GraphValues.vector(this.points.get(next - 1).getRotation()))
                .towards(
                        GraphTurn.of(GraphValues.vector(this.points.get(next).getRotation())),
                        this.part(next, place))
                .angles();
    }

    /** The points that are reached after the first and until the second moment and want to tell so. */
    List<Integer> reached(float after, float until) {
        float length = this.length();
        var found = new TreeMap<Float, Integer>();
        if (length <= 0) return List.of();
        boolean back = this.path.getType() == THERE_AND_BACK;
        float round = !this.isEndless() ? Float.POSITIVE_INFINITY : back ? 2 * length : length;
        int first = this.isEndless() ? (int) (after / round) : 0;
        int last = this.isEndless() ? (int) (until / round) : 0;
        for (int k = first; k <= last; k++) {
            float begin = k == 0 ? 0 : k * round;
            for (int i = 1; i < this.points.size(); i++) {
                if (!this.points.get(i).getIsReported()) continue;
                float there = begin + this.arrivals[i];
                if (there > after && there <= until) found.put(there, this.points.get(i).getId());
                float home = begin + 2 * length - this.arrivals[i];
                if (back && home > there && home > after && home <= until)
                    found.put(home, this.points.get(i).getId());
            }
        }
        return List.copyOf(found.values());
    }
}
