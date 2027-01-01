package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.game.beyond.graph.GraphValues.*;
import emu.grasscutter.net.proto.BeyondGraph.*;
import java.util.*;
import lombok.*;

/** One thing in a level that logic can be attached to: the level itself, a player, an object. */
@Getter
public final class GraphEntity {
    public static final int LEVEL = 1401;
    public static final int OBJECT = 1402;
    public static final int PLAYER = 1403;
    public static final int CHARACTER = 1404;
    public static final int CREATION = 1405;

    static final int CUSTOM_VALUES = 1;
    static final int TRIGGER = 5;
    static final int TRIGGER_SOURCE = 23;
    static final int CLOCKS = 16;
    public static final int OPTION = 17;
    static final int MOTION = 4;
    public static final int NAMEPLATE = 27, BUBBLE = 28;
    private static final int EFFECT = 6, STATUS = 14, SOUND = 29;
    private static final int LOOK = 22;
    private static final _GraphPart NOTHING = _GraphPart.getDefaultInstance();

    private static final int DEPLOYMENT = 1;
    private static final int STATES = 2;
    private static final int MOUNTS = 3;
    private static final int BORN = 4;
    private static final int COLLISION = 5;
    private static final int FACTION = 6;
    private static final int VISIBILITY = 8;
    private static final int TAGS = 17;
    private static final int BATTLE = 7;
    private static final int CREATURE = 9;

    private final int guid;
    private int type;
    /** What it was made from. */
    private final Reference template;

    /** The model or the monster, 0 when there is nothing to see. */
    @Setter private int gadget;

    /** The kind of a creature in the editor. */
    private int creature;
    /** Health, attack, defence and level when they are not the usual ones. */
    private _GraphBattle battle;

    /** Its number in the scene, set by whoever puts it there. */
    @Setter private int entityId;

    /** The player this belongs to, for players and their figures. */
    @Setter private int uid;

    @Setter private boolean onField;
    /** Whether it is there from the start. */
    private boolean born = true;

    @Setter private Vec position = Vec.ZERO;
    @Setter private Vec rotation = Vec.ZERO;
    private Vec scale = new Vec(1, 1, 1);
    /** Color and material, or null when the model looks as usual. */
    @Setter private _GraphLookInfo look;
    @Setter private int faction;
    /** What the whole faction has reached, for players without a result of their own. */
    @Setter private int factionResult = 4100;
    @Setter private GraphEntity owner;
    /** Which layout of the interface a player sees. */
    @Setter private int layout;

    private final Map<String, GraphMotion> motions = new LinkedHashMap<>();
    private final Map<String, GraphClock> clocks = new LinkedHashMap<>();
    private final Map<Integer, Integer> controls = new LinkedHashMap<>();
    /** Results, tasks and whatever else is only counted. */
    private final Map<String, Integer> counters = new HashMap<>();
    /** The lines on the table at the end. */
    private final Map<Integer, Map.Entry<String, String>> scores = new TreeMap<>();

    @Setter private boolean visible = true;
    @Setter private boolean solid = true;
    @Setter private boolean climbable = true;

    private final Set<Integer> tags = new TreeSet<>();
    private final Map<Integer, Integer> states = new TreeMap<>();
    private final Map<String, GraphVariable> variables = new LinkedHashMap<>();
    private final Map<Integer, _GraphComponent> components = new TreeMap<>();
    private final Map<Integer, Boolean> activeComponents = new HashMap<>();
    /** The options and triggers that are switched on, by component. */
    private final Map<Integer, Set<Integer>> activeParts = new HashMap<>();

    private final List<_GraphMount> mounts = new ArrayList<>();
    final List<GraphMachine.Instance> graphs = new ArrayList<>();
    /** What it carries (key "item", "currency") and what it leaves behind ("loot item", "loot currency"). */
    private final Map<String, Map<Reference, Integer>> bags = new HashMap<>();
    /** The points a player can come back at, the last one first. */
    private final Deque<Integer> revivePoints = new ArrayDeque<>();
    /** The class of a player. */
    @Setter private Reference playerClass;
    /** Whether the figure was down when it was last looked at. */
    boolean down;

    /** Special effects that stay, by the number of each. */
    private final Map<Integer, _GraphEffect> effects = new LinkedHashMap<>();
    private final Map<Integer, _GraphSoundInfo> sounds = new LinkedHashMap<>();
    private int lastPart;
    @Setter private _GraphMusic music = _GraphMusic.getDefaultInstance();
    private final List<GraphStatus> statuses = new ArrayList<>();

    /** Who is in which trigger right now. */
    final Map<Integer, Set<GraphEntity>> inside = new HashMap<>();

    GraphEntity(int guid, int type, Reference template, int gadget) {
        this.guid = guid;
        this.type = type;
        this.template = template;
        this.gadget = gadget;
    }

    /** Settings of the entity itself come after those of its template and replace them. */
    void apply(List<_GraphComponent> components, List<_GraphProperty> properties) {
        for (var component : components) {
            this.components.put(component.getType(), component);
            this.activeComponents.put(component.getType(), component.getIsActive());
            for (var value : component.getCustomValues().getValueListList())
                this.variables.put(value.getKey(), GraphVariable.of(value));
            if (component.hasOptions())
                this.activeParts.put(
                        OPTION,
                        parts(
                                component.getOptions().getOptionListList().stream()
                                        .filter(_GraphOption::getIsActive)
                                        .map(_GraphOption::getIndex)));
            if (component.hasTriggers())
                this.activeParts.put(
                        TRIGGER,
                        parts(
                                component.getTriggers().getTriggerListList().stream()
                                        .filter(_GraphTrigger::getIsActive)
                                        .map(_GraphTrigger::getIndex)));
            this.addEffects(component);
            if (component.hasNameplates() || component.hasBubbles())
                this.activeParts.put(
                        component.getType(),
                        parts(
                                this.labels(component.getType()).stream()
                                        .filter(_GraphLabel::getIsActive)
                                        .map(_GraphLabel::getIndex)));
        }
        for (var property : properties)
            switch (property.getType()) {
                case DEPLOYMENT -> {
                    this.position = GraphValues.vector(property.getDeployment().getPosition());
                    this.rotation = GraphValues.vector(property.getDeployment().getRotation());
                    this.scale = GraphValues.vector(property.getDeployment().getScale());
                }
                case STATES -> property.getStates()
                        .getStateListList()
                        .forEach(state -> this.states.put(state.getKey(), state.getValue()));
                case MOUNTS -> {
                    this.mounts.clear();
                    this.mounts.addAll(property.getMounts().getMountListList());
                }
                case LOOK -> this.look = look(property.getLook());
                case BORN -> this.born = property.getBorn().getIsBorn();
                case COLLISION -> {
                    this.solid = property.getCollision().getIsActive();
                    this.climbable = property.getCollision().getIsClimbable();
                }
                case VISIBILITY -> this.visible = property.getVisibility().getIsVisible();
                case FACTION -> this.faction = property.getFaction().getId();
                case BATTLE -> this.battle = property.getBattle();
                case CREATURE -> {
                    this.creature = property.getCreature().getKind();
                    this.type = CREATION;
                }
                case TAGS -> {
                    this.tags.clear();
                    this.tags.addAll(property.getTags().getTagListList());
                }
                default -> {}
            }
    }

    private static Set<Integer> parts(java.util.stream.Stream<Integer> numbers) {
        return new TreeSet<>(numbers.toList());
    }

    boolean isActive(int component) {
        return this.activeComponents.getOrDefault(component, false);
    }

    public boolean isPartActive(int component, int index) {
        return this.activeParts.getOrDefault(component, Set.of()).contains(index);
    }

    void setPartActive(int component, int index, boolean active) {
        var parts = this.activeParts.computeIfAbsent(component, key -> new TreeSet<>());
        if (active) parts.add(index);
        else parts.remove(index);
    }

    private static _GraphLookInfo look(_GraphLook look) {
        return _GraphLookInfo.newBuilder()
                .setIsColored(look.getIsColored())
                .setColor(look.getColor())
                .setOpacity(look.getOpacity())
                .setBlend(look.getBlend())
                .setHasMaterial(look.getHasMaterial())
                .setMaterial(look.getMaterial())
                .setValue7(look.getValue10())
                .setValue8(look.getValue11())
                .setIs9(look.getIs12())
                .setKind10(look.getKind14())
                .build();
    }

    /** The nameplates or text bubbles that were set up in the editor. */
    List<_GraphLabel> labels(int component) {
        var found = this.components.get(component);
        if (found == null) return List.of();
        return component == NAMEPLATE
                ? found.getNameplates().getNameplateListList()
                : found.getBubbles().getBubbleListList();
    }

    /** Those that are to be seen. */
    public List<_GraphLabel> shownLabels(int component) {
        return this.labels(component).stream()
                .filter(label -> this.isPartActive(component, label.getIndex()))
                .toList();
    }

    /** The motions that were set up in the editor. */
    List<_GraphMotionDevice> motionDevices() {
        var component = this.components.get(MOTION);
        return component == null ? List.of() : component.getMotions().getDeviceListList();
    }

    /** The global timers that start together with this entity. */
    List<String> firstClocks() {
        var component = this.components.get(CLOCKS);
        return component == null ? List.of() : component.getCountDowns().getNameListList();
    }

    /** The options the players can choose here. */
    public List<_GraphOption> options() {
        var component = this.components.get(OPTION);
        return component == null ? List.of() : component.getOptions().getOptionListList();
    }

    Map<Reference, Integer> bag(String kind) {
        return this.bags.computeIfAbsent(kind, key -> new LinkedHashMap<>());
    }

    /** The number of the next effect or sound. */
    int nextPart() {
        return ++this.lastPart;
    }

    /** The effects and sounds that belong to it from the start. */
    private void addEffects(_GraphComponent component) {
        for (var start : component.getEffects().getEffectListList()) {
            int id = this.nextPart();
            this.effects.put(
                    id,
                    _GraphEffect.newBuilder()
                            .setId(id)
                            .setNumber(start.getNumber())
                            .setMountPoint(start.getMountPoint())
                            .setMountName(_GraphText.newBuilder().setText(start.getMountPoint()))
                            .setMovesAlong(start.getMovesAlong())
                            .setTurnsAlong(start.getTurnsAlong())
                            .setOffset(start.getOffset())
                            .setRotation(start.getRotation())
                            .setScale(start.getScale())
                            .setAsset(start.getAsset())
                            .addAllNumberList(start.getNumberListList())
                            .setReference9(start.getReference8())
                            .setHasSound(start.getHasSound())
                            .build());
        }
        for (var sound : component.getSounds().getSoundListList()) {
            this.lastPart = Math.max(this.lastPart, sound.getIndex());
            this.sounds.put(sound.getIndex(), _GraphSoundInfo.newBuilder().setSound(sound).build());
        }
    }

    List<_GraphStartStatus> firstStatuses() {
        var component = this.components.get(STATUS);
        return component == null ? List.of() : component.getStatuses().getStatusListList();
    }

    boolean isTriggerSource() {
        return this.components.containsKey(TRIGGER_SOURCE) && this.isActive(TRIGGER_SOURCE);
    }

    List<_GraphTrigger> triggers() {
        var component = this.components.get(TRIGGER);
        return component == null ? List.of() : component.getTriggers().getTriggerListList();
    }

    /** Whether a point of the scene lies in one of the areas, which move and turn with the entity. */
    boolean contains(List<_GraphArea> areas, Vec point) {
        var local = point.minus(this.position).unrotated(this.rotation);
        for (var area : areas) {
            switch (area.getShape()) {
                case 0 -> {
                    var box = area.getBox();
                    var p = local.minus(this.scaled(box.getCenter())).unrotated(
                            GraphValues.vector(box.getRotation()));
                    var half = this.scaled(box.getSize()).times(0.5f);
                    if (Math.abs(p.x()) <= half.x()
                            && Math.abs(p.y()) <= half.y()
                            && Math.abs(p.z()) <= half.z()) return true;
                }
                case 1 -> {
                    var sphere = area.getSphere();
                    if (local.minus(this.scaled(sphere.getCenter())).length()
                            <= sphere.getRadius() * this.scale.x()) return true;
                }
                case 2 -> {
                    var capsule = area.getCapsule();
                    if (upright(
                            local.minus(this.scaled(capsule.getCenter())),
                            GraphValues.vector(capsule.getRotation()),
                            capsule.getRadius() * this.scale.x(),
                            capsule.getHeight() * this.scale.y())) return true;
                }
                case 3 -> {
                    var cylinder = area.getCylinder();
                    if (upright(
                            local.minus(this.scaled(cylinder.getCenter())),
                            GraphValues.vector(cylinder.getRotation()),
                            cylinder.getRadius() * this.scale.x(),
                            cylinder.getHeight() * this.scale.y())) return true;
                }
                default -> {}
            }
        }
        return false;
    }

    private Vec scaled(_GraphVector vector) {
        return new Vec(
                vector.getX() * this.scale.x(),
                vector.getY() * this.scale.y(),
                vector.getZ() * this.scale.z());
    }

    private static boolean upright(Vec point, Vec rotation, float radius, float height) {
        var p = point.unrotated(rotation);
        return Math.abs(p.y()) <= height / 2 && Math.hypot(p.x(), p.z()) <= radius;
    }

    // ---- For the game ----

    /** The motions of an object, and where it is at this moment. */
    _GraphMoveInfo describeMotions(long sceneTime) {
        var begin = this.position;
        for (var motion : this.motions.values()) begin = begin.minus(motion.pathOffset());
        var position = GraphValues.vector(begin);
        var rotation = GraphTurn.of(this.rotation).describe();
        var info =
                _GraphMoveInfo.newBuilder()
                        .setTime(sceneTime)
                        .setStartPosition(position)
                        .setVector3(position)
                        .setVector4(position)
                        // What comes on top of the start, the game adds both
                        .setVector6(_GraphVector.getDefaultInstance())
                        .setRotation7(rotation)
                        .setRotation8(GraphTurn.of(Vec.ZERO).describe());
        this.motions.values().forEach(motion -> info.addMoverList(motion.describe(sceneTime)));
        return info.build();
    }

    public _GraphEntityInfo describe(int entityId, long now, long sceneTime) {
        var info =
                _GraphEntityInfo.newBuilder()
                        .setEntityId(entityId)
                        .setEntityType(this.type)
                        .setIsVisible(this.visible)
                        .setHasCollision(this.solid)
                        .setIsClimbable(this.climbable)
                        .setGuid(this.guid)
                        .setTemplate(
                                _GraphReference.newBuilder()
                                        .setCategory(this.template.category())
                                        .setId(this.template.id()))
                        .addAllTagList(this.tags);
        if (this.type == OBJECT) {
            var gadget =
                    _GraphGadgetInfo.newBuilder()
                            .setGadget(this.gadget)
                            .setScale(GraphValues.vector(this.scale));
            if (this.look != null) gadget.setLook(this.look);
            this.states.forEach(
                    (key, value) ->
                            gadget.addStateList(
                                    _GraphState.newBuilder().setKey(key).setValue(value)));
            info.setGadget(gadget);
        } else if (this.type == PLAYER)
            info.setPlayer(
                    _GraphPlayerInfo.newBuilder()
                            .setUid(this.uid)
                            .setInterface(this.describeInterface())
                            .setPart2(NOTHING)
                            .setPart5(NOTHING)
                            .setPart6(NOTHING)
                            .setPart7(NOTHING)
                            .setPart9(_GraphVector.getDefaultInstance())
                            .setPart11(NOTHING)
                            .setPart13(NOTHING)
                            .setPart14(NOTHING));
        else if (this.type == CREATION) {
            var creature = _GraphCreatureInfo.newBuilder()
                            .setKind(this.creature)
                            .setScale(this.scale.x())
                            .setPart5(NOTHING);
            this.states.forEach(
                    (key, value) ->
                            creature.addStateList(
                                    _GraphState.newBuilder().setKey(key).setValue(value)));
            info.setCreature(creature);
        } else if (this.type == CHARACTER && this.owner != null)
            info.setCharacter(
                    _GraphCharacterInfo.newBuilder()
                            .setPlayerEntityId(this.owner.getEntityId()));
        this.components.forEach((type, component) -> info.addComponentList(this.describeComponent(type, now, sceneTime)));
        // Nodes can add these to an object that had none
        var added = new ArrayList<Integer>();
        if (!this.effects.isEmpty()) added.add(EFFECT);
        if (!this.sounds.isEmpty()) added.add(SOUND);
        if (!this.statuses.isEmpty()) added.add(STATUS);
        added.removeAll(this.components.keySet());
        for (int type : added)
            info.addComponentList(
                    this.describeComponent(type, now, sceneTime).toBuilder().setIsActive(true));
        return info.build();
    }

    private _GraphComponentInfo describeComponent(int component, long now, long sceneTime) {
        var info =
                _GraphComponentInfo.newBuilder()
                        .setType(component)
                        .setIsActive(this.isActive(component));
        if (component == CUSTOM_VALUES) {
            var values = _GraphCustomValueInfo.newBuilder();
            this.variables.values().forEach(variable -> values.addValueList(variable.describe()));
            info.setCustomValues(values);
        } else if (component == OPTION) {
            var options = _GraphOptionInfo.newBuilder();
            for (var option : this.options())
                options.addOptionList(this.describeOption(option));
            info.setOptions(options);
        } else if (component == TRIGGER) {
            var triggers = _GraphTriggerInfo.newBuilder();
            for (var trigger : this.triggers())
                triggers.addTriggerList(
                        _GraphTriggerState.newBuilder().setIndex(trigger.getIndex()));
            info.setTriggers(triggers);
        } else if (component == NAMEPLATE) {
            var nameplates = _GraphNameplateInfo.newBuilder();
            for (var label : this.shownLabels(NAMEPLATE))
                nameplates.addIndexList(label.getIndex()).addKindList(label.getKind());
            info.setNameplates(nameplates);
        } else if (component == BUBBLE) {
            var bubble = _GraphBubbleInfo.newBuilder();
            for (var label : this.shownLabels(BUBBLE))
                bubble.setIndex(label.getIndex()).setKind(label.getKind());
            info.setBubble(bubble);
        } else if (component == EFFECT)
            info.setEffects(_GraphEffectList.newBuilder().addAllEffectList(this.effects.values()));
        else if (component == SOUND)
            info.setSounds(_GraphSoundList.newBuilder().addAllSoundList(this.sounds.values()));
        else if (component == STATUS)
            info.setStatuses(
                    _GraphStatusSlots.newBuilder()
                            .addAllSlotList(
                                    this.statuses.stream()
                                            .map(status -> status.describe(now, sceneTime))
                                            .toList()));
        else if (component == MOTION) info.setMove(this.describeMotions(sceneTime));
        return info.build();
    }

    public _GraphOptionState describeOption(_GraphOption option) {
        return _GraphOptionState.newBuilder()
                .setIndex(option.getIndex())
                .setText(option.getText())
                .setIsActive(this.isPartActive(OPTION, option.getIndex()))
                .build();
    }

    public _GraphInterface describeInterface() {
        var info = _GraphInterface.newBuilder().setLayout(this.layout);
        this.controls.forEach(
                (index, status) ->
                        info.addControlList(
                                _GraphControl.newBuilder().setIndex(index).setStatus(status)));
        return info.build();
    }

    /** How the game has ended for this player: 4101 won, 4102 lost, 4100 nothing of both. */
    public int result() {
        if (this.counters.getOrDefault("escape", 1) == 0) return 4103;
        return this.counters.getOrDefault("PlayerSettlementSuccessStatus", this.factionResult);
    }

    /** Orders those who have won, the highest first. */
    public int ranking() {
        return this.counters.getOrDefault("PlayerSettlementRankingValue", 0);
    }

    /** Names and values for the table of results. */
    public List<Map.Entry<String, String>> scoreLines() {
        return List.copyOf(this.scores.values());
    }

    @Override
    public String toString() {
        return "entity " + Integer.toUnsignedString(this.guid);
    }
}
