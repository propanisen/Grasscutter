package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.game.beyond.graph.GraphValues.*;
import emu.grasscutter.utils.ServerClock;
import java.time.*;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.*;

/** What the nodes do, by the names the editor gives them in English. */
final class GraphNodes {
    /** A node on the line of what happens. */
    interface Action {
        /** True when it simply goes on at the first output, false when that is already done. */
        boolean run(GraphCall call);
    }

    /** A node that only works out values. */
    interface Data {
        void work(GraphCall call);
    }

    private static final Map<String, Action> ACTIONS = new HashMap<>();
    private static final Map<String, Data> DATA = new HashMap<>();

    static {
        flow();
        numbers();
        vectors();
        lists();
        dictionaries();
        GraphEntityNodes.register();
    }

    private GraphNodes() {}

    static Action action(String name) {
        return ACTIONS.get(name);
    }

    static Data data(String name) {
        return DATA.get(name);
    }

    static Set<String> names() {
        var names = new TreeSet<>(ACTIONS.keySet());
        names.addAll(DATA.keySet());
        return names;
    }

    static void act(String name, Consumer<GraphCall> action) {
        ACTIONS.put(
                name,
                call -> {
                    action.accept(call);
                    return true;
                });
    }

    /** A node that decides itself where it goes on. */
    static void branch(String name, Consumer<GraphCall> action) {
        ACTIONS.put(
                name,
                call -> {
                    action.accept(call);
                    return false;
                });
    }

    static void data(String name, Data data) {
        DATA.put(name, data);
    }

    /** A node with a single output. */
    static void value(String name, Function<GraphCall, Object> value) {
        DATA.put(name, call -> call.set(0, value.apply(call)));
    }

    private static void flow() {
        act("PrintString", c -> c.machine.host.print(c.text(0)));
        branch("DoubleBranch", c -> c.flow(c.bool(0) ? 0 : 1));
        branch(
                "MultipleBranches",
                c -> {
                    int index = 0;
                    var wanted = c.in(0);
                    var values = c.list(1);
                    while (index < values.size() && !GraphValues.same(values.get(index), wanted))
                        index++;
                    c.flow(index == values.size() ? 0 : index + 1);
                });
        branch(
                "FiniteLoop",
                c -> {
                    long end = c.integer(1);
                    for (long i = c.integer(0); i <= end && !left(c); i++) {
                        c.set(0, (int) i);
                        c.flow(0);
                    }
                    done(c);
                });
        branch(
                "ListIterationLoop",
                c -> {
                    for (var value : List.copyOf(withoutNull(c.list(0)))) {
                        if (left(c)) break;
                        c.set(0, value);
                        c.flow(0);
                    }
                    done(c);
                });
        act("BreakLoop", c -> {});
        value("GetLocalVariable", GraphNodes::local);
        act(
                "SetLocalVariable",
                c -> {
                    if (c.in(0) instanceof Object[] local) local[0] = c.in(1);
                });
        act(
                "ForwardingEvent",
                c -> {
                    var event = c.frame.event;
                    var target = c.entity(0);
                    if (target != null) c.machine.raise(target, event.name(), event.outputs());
                });
        act(
                "SetNodeGraphVariable",
                c -> {
                    var variable = c.frame.instance.variables().get(c.text(0));
                    if (variable == null) return;
                    var before = variable.getValue();
                    var value = c.in(1);
                    variable.setValue(
                            value == null ? GraphValues.initial(variable.getType()) : value);
                    if (GraphValues.same(before, variable.getValue()) || !unlessForbidden(c, 2)) return;
                    c.machine.raise(
                            c.self(),
                            "WhenNodeGraphVariableChanges",
                            c.self(),
                            c.self().getGuid(),
                            variable.getName(),
                            before,
                            variable.getValue());
                });
        value(
                "GetNodeGraphVariable",
                c -> {
                    var variable = c.frame.instance.variables().get(c.text(0));
                    return variable == null ? null : variable.getValue();
                });
        value("Equal", c -> GraphValues.same(orEmpty(c.in(0), c.in(1)), orEmpty(c.in(1), c.in(0))));
        value(
                "EnumerationsEqual",
                c -> GraphValues.same(orEmpty(c.in(0), c.in(1)), orEmpty(c.in(1), c.in(0))));
    }

    /** An input nobody has filled in counts as zero, like everywhere else. */
    private static Object orEmpty(Object value, Object other) {
        if (value != null || other == null || other instanceof GraphEntity) return value;
        if (other instanceof Integer) return 0;
        if (other instanceof Float) return 0f;
        if (other instanceof Boolean) return false;
        if (other instanceof String) return "";
        return other instanceof Vec ? Vec.ZERO : null;
    }

    private static List<Object> withoutNull(List<Object> list) {
        return list.stream().filter(Objects::nonNull).toList();
    }

    /** Events are sent unless the level says no. */
    static boolean unlessForbidden(GraphCall call, int pin) {
        return call.in(pin) == null || call.bool(pin);
    }

    private static boolean left(GraphCall call) {
        return call.frame.broken.contains(call.node.index());
    }

    private static void done(GraphCall call) {
        call.frame.broken.remove(call.node.index());
        call.flow(1);
    }

    /** The place of a value that lasts as long as the event. */
    private static Object[] local(GraphCall call) {
        var local = call.frame.locals.get(call.node.index());
        if (local == null) {
            local = new Object[] {call.in(0)};
            call.frame.locals.put(call.node.index(), local);
        }
        call.set(1, local[0]);
        return local;
    }

    // ---- Numbers ----

    private static boolean whole(Object... values) {
        return Arrays.stream(values).noneMatch(Float.class::isInstance);
    }

    private static void calculation(String name, IntBinaryOperator whole, BinaryOperator<Float> broken) {
        value(
                name,
                c ->
                        whole(c.in(0), c.in(1))
                                ? (Object) whole.applyAsInt(c.integer(0), c.integer(1))
                                : broken.apply(c.decimal(0), c.decimal(1)));
    }

    private static void decimal(String name, DoubleUnaryOperator operation) {
        value(name, c -> finite(operation.applyAsDouble(c.decimal(0))));
    }

    private static float finite(double value) {
        return Double.isFinite(value) ? (float) value : 0;
    }

    private static void comparison(String name, IntPredicate wanted) {
        value(
                name,
                c ->
                        wanted.test(
                                whole(c.in(0), c.in(1))
                                        ? Integer.compare(c.integer(0), c.integer(1))
                                        : Float.compare(c.decimal(0), c.decimal(1))));
    }

    private static void numbers() {
        calculation("Addition", (a, b) -> a + b, Float::sum);
        calculation("Subtraction", (a, b) -> a - b, (a, b) -> a - b);
        calculation("Multiplication", (a, b) -> a * b, (a, b) -> a * b);
        calculation("Division", (a, b) -> b == 0 ? 0 : a / b, (a, b) -> b == 0 ? 0 : a / b);
        calculation("ModuloOperation", (a, b) -> b == 0 ? 0 : a % b, (a, b) -> b == 0 ? 0 : a % b);
        calculation(
                "Exponentiation",
                (a, b) -> (int) Math.pow(a, b),
                (a, b) -> finite(Math.pow(a, b)));
        calculation("TakeLargerValue", Math::max, Math::max);
        calculation("TakeSmallerValue", Math::min, Math::min);
        value("LogarithmOperation", c -> finite(Math.log(c.decimal(0)) / Math.log(c.decimal(1))));
        value(
                "AbsoluteValueOperation",
                c -> whole(c.in(0)) ? (Object) Math.abs(c.integer(0)) : Math.abs(c.decimal(0)));
        value(
                "SignOperation",
                c ->
                        whole(c.in(0))
                                ? (Object) Integer.signum(c.integer(0))
                                : Math.signum(c.decimal(0)));
        decimal("ArithmeticSquareRootOperation", Math::sqrt);
        value(
                "RangeLimitingOperation",
                c ->
                        whole(c.in(0), c.in(1), c.in(2))
                                ? (Object)
                                        Math.max(c.integer(1), Math.min(c.integer(2), c.integer(0)))
                                : Math.max(c.decimal(1), Math.min(c.decimal(2), c.decimal(0))));
        value(
                "RoundToIntegerOperation",
                c ->
                        (int)
                                switch (c.integer(1)) {
                                    case 700 -> Math.ceil(c.decimal(0));
                                    case 701 -> Math.floor(c.decimal(0));
                                    case 703 -> (double) (long) c.decimal(0);
                                    default -> Math.floor(c.decimal(0) + 0.5);
                                });
        decimal("SineFunction", Math::sin);
        decimal("CosineFunction", Math::cos);
        decimal("TangentFunction", Math::tan);
        decimal("ArcsineFunction", Math::asin);
        decimal("ArccosineFunction", Math::acos);
        decimal("ArctangentFunction", Math::atan);
        decimal("RadiansToDegrees", Math::toDegrees);
        decimal("DegreesToRadians", Math::toRadians);
        value("Pi", c -> (float) Math.PI);

        comparison("LessThan", result -> result < 0);
        comparison("LessThanOrEqualTo", result -> result <= 0);
        comparison("GreaterThan", result -> result > 0);
        comparison("GreaterThanOrEqualTo", result -> result >= 0);
        value("LogicalANDOperation", c -> c.bool(0) && c.bool(1));
        value("LogicalOROperation", c -> c.bool(0) || c.bool(1));
        value("LogicalXOROperation", c -> c.bool(0) ^ c.bool(1));
        value("LogicalNOTOperation", c -> !c.bool(0));

        value("LeftShiftOperation", c -> c.integer(0) << c.integer(1));
        value("RightShiftOperation", c -> c.integer(0) >> c.integer(1));
        value("BitwiseAND", c -> c.integer(0) & c.integer(1));
        value("BitwiseOR", c -> c.integer(0) | c.integer(1));
        value("XORExclusiveOR", c -> c.integer(0) ^ c.integer(1));
        value("BitwiseComplement", c -> ~c.integer(0));
        value(
                "ReadByBit",
                c -> (c.integer(0) & bits(c.integer(1), c.integer(2))) >>> c.integer(1));
        value(
                "WriteByBit",
                c -> {
                    int bits = bits(c.integer(2), c.integer(3));
                    return c.integer(0) & ~bits | c.integer(1) << c.integer(2) & bits;
                });

        value(
                "GetRandomFloatingPointNumber",
                c -> {
                    float low = Math.min(c.decimal(0), c.decimal(1));
                    float high = Math.max(c.decimal(0), c.decimal(1));
                    return low + (high - low) * ThreadLocalRandom.current().nextFloat();
                });
        value(
                "GetRandomInteger",
                c -> {
                    int low = Math.min(c.integer(0), c.integer(1));
                    int high = Math.max(c.integer(0), c.integer(1));
                    return (int) ThreadLocalRandom.current().nextLong(low, high + 1L);
                });
        value("WeightedRandom", c -> weighted(c.list(0)));
        value("DataTypeConversion", GraphNodes::convert);

        value("QueryTimestampUTC0", c -> (int) (System.currentTimeMillis() / 1000));
        value(
                "QueryServerTimeZone",
                c ->
                        ServerClock.zone().getRules().getOffset(Instant.now()).getTotalSeconds()
                                / 3600);
        data(
                "CalculateFormattedTimeFromTimestamp",
                c -> {
                    var time = LocalDateTime.ofEpochSecond(c.integer(0), 0, ZoneOffset.UTC);
                    c.set(0, time.getYear());
                    c.set(1, time.getMonthValue());
                    c.set(2, time.getDayOfMonth());
                    c.set(3, time.getHour());
                    c.set(4, time.getMinute());
                    c.set(5, time.getSecond());
                });
        value(
                "CalculateTimestampFromFormattedTime",
                c ->
                        (int)
                                LocalDateTime.of(
                                                c.integer(0),
                                                c.integer(1),
                                                c.integer(2),
                                                c.integer(3),
                                                c.integer(4),
                                                c.integer(5))
                                        .toEpochSecond(ZoneOffset.UTC));
        value(
                "CalculateDayOfTheWeekFromTimestamp",
                c ->
                        LocalDateTime.ofEpochSecond(c.integer(0), 0, ZoneOffset.UTC)
                                .getDayOfWeek()
                                .getValue());
    }

    private static int bits(int from, int to) {
        if (from < 0 || to > 31 || from > to) return 0;
        return (int) ((1L << to - from + 1) - 1 << from);
    }

    private static int weighted(List<Object> weights) {
        long sum = weights.stream().mapToLong(w -> Math.max(0, GraphValues.integer(w))).sum();
        if (sum == 0) return 0;
        long left = ThreadLocalRandom.current().nextLong(sum);
        int index = 0;
        while ((left -= Math.max(0, GraphValues.integer(weights.get(index)))) >= 0) index++;
        return index;
    }

    /** There is a node of its own for every pair of types that can be converted. */
    private static Object convert(GraphCall c) {
        return switch (c.node.id()) {
            case 180 -> c.bool(0);
            case 181 -> c.decimal(0);
            case 185, 187 -> c.integer(0);
            default -> c.text(0);
        };
    }

    // ---- Vectors ----

    private static void vectors() {
        data(
                "Split3DVector",
                c -> {
                    c.set(0, c.vec(0).x());
                    c.set(1, c.vec(0).y());
                    c.set(2, c.vec(0).z());
                });
        value("Create3DVector", c -> new Vec(c.decimal(0), c.decimal(1), c.decimal(2)));
        value("3DVectorAddition", c -> c.vec(0).plus(c.vec(1)));
        value("3DVectorSubtraction", c -> c.vec(0).minus(c.vec(1)));
        value("3DVectorZoom", c -> c.vec(0).times(c.decimal(1)));
        value(
                "3DVectorAngle",
                c ->
                        finite(
                                Math.acos(
                                        Math.max(
                                                -1,
                                                Math.min(
                                                        1,
                                                        c.vec(0)
                                                                .normalized()
                                                                .dot(c.vec(1).normalized()))))));
        value("3DVectorNormalization", c -> c.vec(0).normalized());
        value("3DVectorModuloOperation", c -> c.vec(0).length());
        value("3DVectorDotProduct", c -> c.vec(0).dot(c.vec(1)));
        value("3DVectorCrossProduct", c -> c.vec(0).cross(c.vec(1)));
        value("3DVectorRotation", c -> c.vec(1).rotated(c.vec(0)));
        value("DistanceBetweenTwoCoordinatePoints", c -> c.vec(0).minus(c.vec(1)).length());
        value("DirectionVectorToRotation", c -> direction(c.vec(0), c.vec(1)));
        value("3DVectorZeroVector", c -> Vec.ZERO);
        value("3DVectorUp", c -> new Vec(0, 1, 0));
        value("3DVectorDown", c -> new Vec(0, -1, 0));
        value("3DVectorLeft", c -> new Vec(-1, 0, 0));
        value("3DVectorRight", c -> new Vec(1, 0, 0));
        value("3DVectorForward", c -> new Vec(0, 0, 1));
        value("3DVectorBackward", c -> new Vec(0, 0, -1));
    }

    /** The angles of something that looks this way with its upper side towards the other vector. */
    private static Vec direction(Vec forward, Vec up) {
        var ahead = forward.normalized();
        if (ahead.length() == 0) return Vec.ZERO;
        float y = (float) Math.toDegrees(Math.atan2(ahead.x(), ahead.z()));
        float x = (float) Math.toDegrees(-Math.asin(Math.max(-1, Math.min(1, ahead.y()))));
        var straight = up.unrotated(new Vec(x, y, 0));
        float z = (float) Math.toDegrees(Math.atan2(-straight.x(), straight.y()));
        return new Vec(x, y, z);
    }

    // ---- Lists ----

    private static void lists() {
        value("GetListLength", c -> c.list(0).size());
        value(
                "GetCorrespondingValueFromList",
                c -> {
                    int index = c.integer(1);
                    return inside(c.list(0), index) ? c.list(0).get(index) : null;
                });
        value(
                "ListIncludesThisValue",
                c -> c.list(0).stream().anyMatch(value -> GraphValues.same(value, c.in(1))));
        value(
                "SearchListAndReturnValueID",
                c -> {
                    var found = new ArrayList<Object>();
                    var list = c.list(0);
                    for (int i = 0; i < list.size(); i++)
                        if (GraphValues.same(list.get(i), c.in(1))) found.add(i);
                    return found;
                });
        value(
                "GetMaximumValueFromList",
                c -> withoutNull(c.list(0)).stream().max(GraphValues::compare).orElse(null));
        value(
                "GetMinimumValueFromList",
                c -> withoutNull(c.list(0)).stream().min(GraphValues::compare).orElse(null));
        value(
                "AssemblyList",
                c -> {
                    var list = new ArrayList<Object>();
                    int count = Math.min(100, c.integer(0));
                    for (int i = 1; i <= count; i++) list.add(c.in(i));
                    return list;
                });
        act(
                "InsertValueIntoList",
                c -> {
                    var list = c.list(0);
                    if (list.size() < GraphMachine.MAX_LIST)
                        list.add(Math.max(0, Math.min(list.size(), c.integer(1))), c.in(2));
                });
        act(
                "SetListValue",
                c -> {
                    if (inside(c.list(0), c.integer(1))) c.list(0).set(c.integer(1), c.in(2));
                });
        act(
                "RemoveValueFromList",
                c -> {
                    int index = c.integer(1);
                    if (inside(c.list(0), index)) c.list(0).remove(index);
                });
        act("ClearList", c -> c.list(0).clear());
        act(
                "ConcatenateList",
                c -> {
                    var added = List.copyOf(withoutNull(c.list(1)));
                    if (c.list(0).size() + added.size() <= GraphMachine.MAX_LIST)
                        c.list(0).addAll(added);
                });
        act("ListSorting", c -> sort(c.list(0), c.integer(1)));
        act("RandomDeckSelectorSelectionList", c -> sort(c.list(0), 602));
    }

    private static boolean inside(List<Object> list, int index) {
        return index >= 0 && index < list.size();
    }

    private static void sort(List<Object> list, int order) {
        if (order == 602) Collections.shuffle(list);
        else list.sort(order == 601 ? (a, b) -> GraphValues.compare(b, a) : GraphValues::compare);
    }

    // ---- Dictionaries ----

    private static void dictionaries() {
        act(
                "SetOrAddKeyValuePairToDictionary",
                c -> {
                    if (c.dictionary(0).size() < GraphMachine.MAX_LIST)
                        c.dictionary(0).put(c.in(1), c.in(2));
                });
        act("RemoveKeyValuePairsFromDictionaryByKey", c -> c.dictionary(0).remove(c.in(1)));
        act("ClearDictionary", c -> c.dictionary(0).clear());
        value("QueryDictionaryValueByKey", c -> c.dictionary(0).get(c.in(1)));
        value("QueryIfDictionaryContainsSpecificKey", c -> c.dictionary(0).containsKey(c.in(1)));
        value(
                "QueryIfDictionaryContainsSpecificValue",
                c ->
                        c.dictionary(0).values().stream()
                                .anyMatch(value -> GraphValues.same(value, c.in(1))));
        value("GetListOfKeysFromDictionary", c -> new ArrayList<>(c.dictionary(0).keySet()));
        value("GetListOfValuesFromDictionary", c -> new ArrayList<>(c.dictionary(0).values()));
        value("QueryDictionaryLength", c -> c.dictionary(0).size());
        value(
                "CreateDictionary",
                c -> {
                    var made = new LinkedHashMap<Object, Object>();
                    int count = Math.min(c.list(0).size(), c.list(1).size());
                    for (int i = 0; i < count; i++) made.put(c.list(0).get(i), c.list(1).get(i));
                    return made;
                });
        value(
                "AssemblyDictionary",
                c -> {
                    var made = new LinkedHashMap<Object, Object>();
                    int count = Math.min(50, c.integer(0));
                    for (int i = 0; i < count; i++) made.put(c.in(1 + 2 * i), c.in(2 + 2 * i));
                    return made;
                });
        act("SortDictionaryByKey", c -> sorted(c, Map.Entry::getKey));
        act("SortDictionaryByValue", c -> sorted(c, Map.Entry::getValue));
    }

    private static void sorted(GraphCall c, Function<Map.Entry<Object, Object>, Object> by) {
        var entries = new ArrayList<>(c.dictionary(0).entrySet());
        Comparator<Map.Entry<Object, Object>> order =
                (a, b) -> GraphValues.compare(by.apply(a), by.apply(b));
        entries.sort(c.integer(1) == 601 ? order.reversed() : order);
        c.set(0, new ArrayList<>(entries.stream().map(Map.Entry::getKey).toList()));
        c.set(1, new ArrayList<>(entries.stream().map(Map.Entry::getValue).toList()));
    }
}
