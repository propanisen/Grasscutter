package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.net.proto.BeyondGraph.*;
import java.util.*;

/**
 * The values of the logic. Numbers, ids and choices from a list are Integers, everything else has the
 * obvious type; lists and dictionaries are shared, so a node that changes one changes it everywhere.
 */
public final class GraphValues {
    static final int ENTITY = 1;
    static final int GUID = 2;
    static final int INT = 3;
    static final int BOOL = 4;
    static final int FLOAT = 5;
    static final int STRING = 6;
    static final int VECTOR = 12;
    static final int ENUM = 14;

    /** The type of a list for the type of its values. */
    private static final Map<Integer, Integer> LISTS =
            Map.ofEntries(
                    Map.entry(ENTITY, 13),
                    Map.entry(GUID, 7),
                    Map.entry(INT, 8),
                    Map.entry(BOOL, 9),
                    Map.entry(FLOAT, 10),
                    Map.entry(STRING, 11),
                    Map.entry(VECTOR, 15),
                    Map.entry(17, 24),
                    Map.entry(20, 22),
                    Map.entry(21, 23),
                    Map.entry(25, 26),
                    Map.entry(ENUM, 29),
                    Map.entry(30, 31));

    public record Vec(float x, float y, float z) {
        public static final Vec ZERO = new Vec(0, 0, 0);

        Vec plus(Vec other) {
            return new Vec(this.x + other.x, this.y + other.y, this.z + other.z);
        }

        Vec times(float factor) {
            return new Vec(this.x * factor, this.y * factor, this.z * factor);
        }

        Vec minus(Vec other) {
            return this.plus(other.times(-1));
        }

        float dot(Vec other) {
            return this.x * other.x + this.y * other.y + this.z * other.z;
        }

        Vec cross(Vec other) {
            return new Vec(
                    this.y * other.z - this.z * other.y,
                    this.z * other.x - this.x * other.z,
                    this.x * other.y - this.y * other.x);
        }

        float length() {
            return (float) Math.sqrt(this.dot(this));
        }

        Vec normalized() {
            float length = this.length();
            return length < 1e-6f ? ZERO : this.times(1 / length);
        }

        /** Turned by angles in degrees the way the game does it: first z, then x, then y. */
        Vec rotated(Vec angles) {
            double a = Math.toRadians(angles.z);
            double b = Math.toRadians(angles.x);
            double c = Math.toRadians(angles.y);
            double x1 = this.x * Math.cos(a) - this.y * Math.sin(a);
            double y1 = this.x * Math.sin(a) + this.y * Math.cos(a);
            double y2 = y1 * Math.cos(b) - this.z * Math.sin(b);
            double z2 = y1 * Math.sin(b) + this.z * Math.cos(b);
            return new Vec(
                    (float) (x1 * Math.cos(c) + z2 * Math.sin(c)),
                    (float) y2,
                    (float) (-x1 * Math.sin(c) + z2 * Math.cos(c)));
        }

        /** The opposite of {@link #rotated}. */
        Vec unrotated(Vec angles) {
            double a = Math.toRadians(angles.z);
            double b = Math.toRadians(angles.x);
            double c = Math.toRadians(angles.y);
            double x1 = this.x * Math.cos(c) - this.z * Math.sin(c);
            double z1 = this.x * Math.sin(c) + this.z * Math.cos(c);
            double y2 = this.y * Math.cos(b) + z1 * Math.sin(b);
            double z2 = -this.y * Math.sin(b) + z1 * Math.cos(b);
            return new Vec(
                    (float) (x1 * Math.cos(a) + y2 * Math.sin(a)),
                    (float) (-x1 * Math.sin(a) + y2 * Math.cos(a)),
                    (float) z2);
        }
    }

    /** A template or setting of the level (category 1) or of the game (category 0). */
    public record Reference(int category, int id) {}

    /** An entity by its number, before the level knows all of its entities. */
    record EntityNumber(int guid) {}

    private GraphValues() {}

    static int listOf(int type) {
        return LISTS.getOrDefault(type, 0);
    }

    static Vec vector(_GraphVector vector) {
        return new Vec(vector.getX(), vector.getY(), vector.getZ());
    }

    static _GraphVector vector(Vec vector) {
        return _GraphVector.newBuilder()
                .setX(vector.x)
                .setY(vector.y)
                .setZ(vector.z)
                .build();
    }

    private static Reference reference(_GraphReference reference) {
        return new Reference(reference.getCategory(), reference.getId());
    }

    private static _GraphReference reference(Reference reference) {
        return _GraphReference.newBuilder()
                .setCategory(reference.category)
                .setId(reference.id)
                .build();
    }

    /** What stands in the file, or null when nothing is set. */
    static Object read(_GraphValue value) {
        return switch (value.getDetailCase()) {
            case ENTITY -> new EntityNumber(value.getEntity().getValue());
            case GUID -> value.getGuid().getValue();
            case INT -> value.getInt().getValue();
            case BOOL -> value.getBool().getValue();
            case FLOAT -> value.getFloat().getValue();
            case STRING -> value.getString().getValue();
            case GUID_LIST -> new ArrayList<Object>(value.getGuidList().getValueListList());
            case INT_LIST -> new ArrayList<Object>(value.getIntList().getValueListList());
            case BOOL_LIST -> new ArrayList<Object>(value.getBoolList().getValueListList());
            case FLOAT_LIST -> new ArrayList<Object>(value.getFloatList().getValueListList());
            case STRING_LIST -> new ArrayList<Object>(value.getStringList().getValueListList());
            case VECTOR -> vector(value.getVector().getValue());
            case ENTITY_LIST -> list(
                    value.getEntityList().getValueListList().stream().map(EntityNumber::new).toList());
            case ENUM -> value.getEnum().getValue();
            case VECTOR_LIST -> list(
                    value.getVectorList().getValueListList().stream()
                            .map(GraphValues::vector)
                            .toList());
            case FACTION -> value.getFaction().getValue();
            case COMPONENT -> value.getComponent().getValue();
            case CONFIG -> reference(value.getConfig().getValue());
            case PREFAB -> reference(value.getPrefab().getValue());
            case CONFIG_LIST -> references(value.getConfigList());
            case PREFAB_LIST -> references(value.getPrefabList());
            case FACTION_LIST -> new ArrayList<Object>(value.getFactionList().getValueListList());
            case STRUCT -> values(value.getStruct());
            case STRUCT_LIST -> values(value.getStructList());
            case DICT -> dictionary(value.getDict());
            case ENUM_LIST -> new ArrayList<Object>(value.getEnumList().getValueListList());
            case UID -> value.getUid().getValue();
            case UID_LIST -> new ArrayList<Object>(value.getUidList().getValueListList());
            case DETAIL_NOT_SET -> null;
        };
    }

    private static List<Object> list(List<?> values) {
        return new ArrayList<>(values);
    }

    private static List<Object> references(_GraphReferenceList list) {
        return list(list.getValueListList().stream().map(GraphValues::reference).toList());
    }

    private static List<Object> values(_GraphValueList list) {
        var result = new ArrayList<Object>();
        list.getValueListList().forEach(value -> result.add(read(value)));
        return result;
    }

    /** Pairs, each as a structure of two values or one value after the other. */
    private static Map<Object, Object> dictionary(_GraphValueList list) {
        var result = new LinkedHashMap<Object, Object>();
        var values = list.getValueListList();
        if (values.stream().allMatch(_GraphValue::hasStruct))
            for (var pair : values) {
                var both = values(pair.getStruct());
                if (both.size() == 2) result.put(both.get(0), both.get(1));
            }
        else
            for (int i = 0; i + 1 < values.size(); i += 2)
                result.put(read(values.get(i)), read(values.get(i + 1)));
        return result;
    }

    /** A value the way the game wants to have it; the type is the one the level declares. */
    static _GraphValue write(int type, Object value) {
        var result =
                _GraphValue.newBuilder()
                        .setType(type)
                        .setTypeInfo(_GraphType.newBuilder().setType(type));
        switch (type) {
            case ENTITY -> result.setEntity(number(entityId(value)));
            case GUID -> result.setGuid(number(integer(value)));
            case INT -> result.setInt(_GraphInt.newBuilder().setValue(integer(value)));
            case BOOL -> result.setBool(_GraphBool.newBuilder().setValue(bool(value)));
            case FLOAT -> result.setFloat(_GraphFloat.newBuilder().setValue(decimal(value)));
            case STRING -> result.setString(_GraphString.newBuilder().setValue(text(value)));
            case 7 -> result.setGuidList(numbers(value));
            case 8 -> result.setIntList(
                    _GraphIntList.newBuilder()
                            .addAllValueList(
                                    list(value).stream().map(GraphValues::integer).toList()));
            case 9 -> result.setBoolList(
                    _GraphBoolList.newBuilder()
                            .addAllValueList(
                                    list(value).stream().map(GraphValues::bool).toList()));
            case 10 -> result.setFloatList(
                    _GraphFloatList.newBuilder()
                            .addAllValueList(
                                    list(value).stream().map(GraphValues::decimal).toList()));
            case 11 -> result.setStringList(
                    _GraphStringList.newBuilder()
                            .addAllValueList(
                                    list(value).stream().map(GraphValues::text).toList()));
            case VECTOR -> result.setVector(
                    _GraphVectorValue.newBuilder().setValue(vector(vec(value))));
            case 13 -> result.setEntityList(
                    _GraphNumberList.newBuilder()
                            .addAllValueList(
                                    list(value).stream().map(GraphValues::entityId).toList()));
            case ENUM -> result.setEnum(number(integer(value)));
            case 15 -> result.setVectorList(
                    _GraphVectorList.newBuilder()
                            .addAllValueList(
                                    list(value).stream().map(v -> vector(vec(v))).toList()));
            case 17 -> result.setFaction(number(integer(value)));
            case 18 -> result.setComponent(number(integer(value)));
            case 20 -> result.setConfig(
                    _GraphReferenceValue.newBuilder().setValue(reference(ref(value))));
            case 21 -> result.setPrefab(
                    _GraphReferenceValue.newBuilder().setValue(reference(ref(value))));
            case 24 -> result.setFactionList(numbers(value));
            case 29 -> result.setEnumList(numbers(value));
            case 30 -> result.setUid(number(integer(value)));
            case 31 -> result.setUidList(numbers(value));
            default -> {
                // Structures and dictionaries stay on the server.
            }
        }
        return result.build();
    }

    private static _GraphNumber number(int value) {
        return _GraphNumber.newBuilder().setValue(value).build();
    }

    private static _GraphNumberList numbers(Object value) {
        return _GraphNumberList.newBuilder()
                .addAllValueList(list(value).stream().map(GraphValues::integer).toList())
                .build();
    }

    private static int entityId(Object value) {
        return value instanceof GraphEntity entity ? entity.getEntityId() : 0;
    }

    // ---- What a node gets when it asks for a type. Something missing counts as zero or empty. ----

    static int integer(Object value) {
        if (value instanceof Integer number) return number;
        if (value instanceof Float number) return number.intValue();
        return Boolean.TRUE.equals(value) ? 1 : 0;
    }

    static float decimal(Object value) {
        return value instanceof Number number ? number.floatValue() : 0;
    }

    static boolean bool(Object value) {
        return value instanceof Integer number ? number != 0 : Boolean.TRUE.equals(value);
    }

    static Vec vec(Object value) {
        return value instanceof Vec vector ? vector : Vec.ZERO;
    }

    static Reference ref(Object value) {
        return value instanceof Reference reference ? reference : new Reference(0, 0);
    }

    static GraphEntity entity(Object value) {
        return value instanceof GraphEntity entity ? entity : null;
    }

    @SuppressWarnings("unchecked")
    static List<Object> list(Object value) {
        return value instanceof List<?> list ? (List<Object>) list : new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    static Map<Object, Object> dictionary(Object value) {
        return value instanceof Map<?, ?> map ? (Map<Object, Object>) map : new LinkedHashMap<>();
    }

    static String text(Object value) {
        if (value == null) return "";
        if (value instanceof Float number) {
            var text = String.format(Locale.ROOT, "%.2f", number);
            return text.replaceAll("\\.?0+$", "").replaceAll("^-0$", "0");
        }
        if (value instanceof Vec v) return "(" + text(v.x) + ", " + text(v.y) + ", " + text(v.z) + ")";
        if (value instanceof GraphEntity entity) return Integer.toUnsignedString(entity.getGuid());
        return value.toString();
    }

    /** What a variable has as long as nobody has given it a value. */
    static Object initial(int type) {
        return switch (type) {
            case GUID, INT, ENUM, 17, 18, 30 -> 0;
            case BOOL -> false;
            case FLOAT -> 0f;
            case STRING -> "";
            case VECTOR -> Vec.ZERO;
            case 20, 21 -> new Reference(0, 0);
            case 27 -> new LinkedHashMap<>();
            case 25 -> new ArrayList<>();
            default -> LISTS.containsValue(type) ? new ArrayList<>() : null;
        };
    }

    /** A copy whose lists can be changed without changing the original. */
    static Object copy(Object value) {
        if (value instanceof List<?> list) return new ArrayList<Object>(list);
        if (value instanceof Map<?, ?> map) return new LinkedHashMap<Object, Object>(map);
        return value;
    }

    static boolean same(Object left, Object right) {
        if (left instanceof Float || right instanceof Float)
            return Math.abs(decimal(left) - decimal(right)) < 1e-5f;
        return Objects.equals(left, right);
    }

    static int compare(Object left, Object right) {
        if (left instanceof String || right instanceof String)
            return text(left).compareTo(text(right));
        if (left instanceof Integer && right instanceof Integer)
            return Integer.compare((Integer) left, (Integer) right);
        return Float.compare(decimal(left), decimal(right));
    }
}
