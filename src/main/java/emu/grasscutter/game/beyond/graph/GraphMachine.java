package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.beyond.graph.GraphValues.*;
import emu.grasscutter.net.proto.BeyondGraph.*;
import java.util.*;
import java.util.function.IntUnaryOperator;
import lombok.Getter;

/**
 * Runs the logic of one level while it is played: something happens to an entity, and the graphs
 * attached to it follow the lines from the node of this event. Values are only worked out when a
 * node needs them.
 */
public final class GraphMachine {
    public static final int LEVEL_GUID = 1094713345;
    static final int FIRST_PLAYER_GUID = 1086324738;
    /** The template of the figures the players walk around with. */
    private static final Reference CHARACTER_TEMPLATE = new Reference(1, 1090519041);

    /** So many nodes may run at once. A level that needs more goes round in circles. */
    private static final int MAX_STEPS = 100_000;

    /** An event of our own: some logic may not be needed any more. */
    static final String UNMOUNT = "unmount";

    static final int MAX_ENTITIES = 2000;
    static final int MAX_LIST = 10_000;
    private static final float SHORTEST_TIMER = 0.1f;

    record Input(int node, int pin, Object value) {}

    record Target(int node, int pin) {}

    record Node(
            int index,
            int id,
            String name,
            Map<Integer, Input> inputs,
            Map<Integer, List<Target>> flows) {}

    record Graph(int id, Map<Integer, Node> nodes, List<_GraphVariable> variables) {}

    /** A graph on one entity, with its own variables. */
    record Instance(GraphEntity entity, Graph graph, Map<String, GraphVariable> variables) {}

    /** One event on its way through a graph. */
    static final class Frame {
        final Instance instance;
        final Event event;
        final Map<Integer, GraphCall> done = new HashMap<>();
        final Map<Integer, Object[]> locals = new HashMap<>();
        final Set<Integer> broken = new HashSet<>();
        /** What has been worked out for the node that runs right now. */
        Map<Integer, GraphCall> worked = new HashMap<>();

        Frame(Instance instance, Event event) {
            this.instance = instance;
            this.event = event;
        }
    }

    record Event(GraphEntity entity, String name, Object[] outputs) {}

    private static final class Timer {
        final GraphEntity entity;
        final String name;
        final boolean loop;
        final List<Float> sequence;
        final int context;
        long started;
        long paused;
        int next;
        int round;

        Timer(GraphEntity entity, String name, boolean loop, List<Float> sequence, int context) {
            this.entity = entity;
            this.name = name;
            this.loop = loop;
            this.sequence = sequence;
            this.context = context;
        }

        long due() {
            return this.started + (long) (this.sequence.get(this.next) * 1000);
        }
    }

    final GraphHost host;
    private final IntUnaryOperator gadgets;
    private final IntUnaryOperator monsters;
    private final List<_GraphLayout> layouts;
    private final Map<String, _GraphGlobalTimer> clocks = new HashMap<>();
    private final Map<Integer, Graph> graphs = new HashMap<>();
    /** The kinds of nodes that only this level has, for example those of its signals. */
    private final Map<Integer, _GraphOwnNode> ownNodes = new HashMap<>();
    private final Map<Integer, _GraphTemplateData> templates = new HashMap<>();
    private final Map<Integer, _GraphPoint> points = new TreeMap<>();
    @Getter private final Map<Integer, GraphPath> paths = new HashMap<>();
    /** All entities the file knows, whether they are there or not. */
    private final Map<Integer, GraphEntity> known = new LinkedHashMap<>();

    private final Set<GraphEntity> alive = new LinkedHashSet<>();
    private final Deque<Event> events = new ArrayDeque<>();
    private final List<Timer> timers = new ArrayList<>();
    private final Set<String> reported = new HashSet<>();
    private final Map<Integer, GraphEntity> characters = new LinkedHashMap<>();
    private final Map<Integer, Integer> starts = new HashMap<>();
    private final Map<Integer, _GraphGroup> groups = new TreeMap<>();
    @Getter private final Set<Integer> activeGroups = new TreeSet<>();
    /** The results of whole factions, by name and faction. */
    @Getter private final Map<String, Integer> factionCounters = new HashMap<>();

    final GraphStatuses statuses;

    @Getter private boolean settled;
    private boolean started;
    private boolean running;
    private boolean closed;
    private int steps;
    private long now;
    private long begin;

    /**
     * @param gadgets the model for an object of the game, 0 when there is none
     * @param monsters the monster for a kind of creature, 0 when there is none
     */
    public GraphMachine(
            _GraphLevelFile file,
            GraphHost host,
            IntUnaryOperator gadgets,
            IntUnaryOperator monsters) {
        this.host = host;
        this.gadgets = gadgets;
        this.monsters = monsters;
        for (var node : file.getLogic().getOwnNodeListList()) this.ownNodes.put(node.getId(), node);
        for (var graph : file.getLogic().getGraphListList())
            this.graphs.put(graph.getId(), this.read(graph));
        for (var template : file.getData().getTemplateListList())
            this.templates.put(template.getId(), template.getData());
        for (var timer : file.getData().getGlobalTimerListList())
            this.clocks.put(timer.getName(), timer);
        this.layouts = file.getData().getLayouts().getLayoutListList();
        for (var path : file.getData().getPathListList())
            this.paths.put(path.getId(), new GraphPath(path));
        for (var point : file.getData().getPointListList()) this.points.put(point.getId(), point);
        for (var start : file.getData().getStarts().getStartListList())
            if (start.getId() == file.getData().getStarts().getActive()
                    || file.getData().getStarts().getActive() == 0)
                start.getPlayerGuidListList()
                        .forEach(guid -> this.starts.put(guid, start.getPoint()));
        for (var group : file.getData().getGroupListList()) {
            this.groups.put(group.getId(), group);
            if (group.getIsActive()) this.activeGroups.add(group.getId());
        }
        this.statuses = new GraphStatuses(this, file.getData().getConfigListList());
        for (var entity : file.getData().getEntityListList()) {
            var template =
                    new Reference(
                            entity.getTemplate().getCategory(), entity.getTemplate().getId());
            var made = this.make(entity.getGuid(), template);
            made.apply(
                    entity.getComponentListList().stream()
                            .map(_GraphEntityComponent::getData)
                            .toList(),
                    entity.getPropertyListList());
            this.dress(made);
            this.known.put(made.getGuid(), made);
        }
        this.known.computeIfAbsent(LEVEL_GUID, guid -> this.make(guid, new Reference(0, 0)));
    }

    private static final int SEND = 4, WAIT = 5, SEND_TO_SCRIPT = 71002;

    private static String signalEvent(String signal) {
        return "MonitorSignal " + signal;
    }

    private String nameOf(_GraphReference kind) {
        int id = kind.getId();
        if (kind.getCategory() == 0)
            return GraphNodeTable.find(id).map(GraphNodeTable.Kind::name).orElse("node " + id);
        var own = this.ownNodes.get(id);
        if (own == null) return "own node " + id;
        return switch (own.getKind()) {
            case SEND -> "SendSignal";
            case WAIT -> signalEvent(own.getDetail().getSignal().getName());
            case SEND_TO_SCRIPT -> "SendSignalToClient";
            default -> "own node of kind " + own.getKind();
        };
    }

    /** Every entity of the level can wait for a signal. */
    void send(GraphCall call) {
        var own = this.ownNodes.get(call.node.id());
        if (own == null) return;
        var outputs = new Object[own.getInputListCount() + 3];
        for (int pin = 0; pin < own.getInputListCount(); pin++) {
            var value = call.in(pin);
            outputs[pin + 3] =
                    value != null
                            ? value
                            : GraphValues.initial(own.getInputList(pin).getType().getType());
        }
        outputs[2] = call.self();
        for (var entity : List.copyOf(this.alive)) {
            if (entity.graphs.isEmpty()) continue;
            var received = outputs.clone();
            received[0] = entity;
            received[1] = entity.getGuid();
            this.raise(entity, signalEvent(own.getDetail().getSignal().getName()), received);
        }
    }

    private Graph read(_Graph graph) {
        var nodes = new TreeMap<Integer, Node>();
        for (var node : graph.getNodeListList()) {
            var inputs = new HashMap<Integer, Input>();
            for (var input : node.getInputListList())
                inputs.put(
                        input.getPin(),
                        new Input(
                                input.getSourceNode(),
                                input.getSourcePin(),
                                GraphValues.read(input.getValue())));
            var flows = new HashMap<Integer, List<Target>>();
            for (var flow : node.getFlowListList())
                flows.put(
                        flow.getPin(),
                        flow.getTargetListList().stream()
                                .map(target -> new Target(target.getNode(), target.getPin()))
                                .toList());
            int id = node.getKind().getId();
            var name = this.nameOf(node.getKind());
            nodes.put(node.getIndex(), new Node(node.getIndex(), id, name, inputs, flows));
        }
        return new Graph(graph.getId(), nodes, graph.getVariableListList());
    }

    private GraphEntity make(int guid, Reference template) {
        var data = template.category() == 1 ? this.templates.get(template.id()) : null;
        int type = GraphEntity.OBJECT;
        int gadget = 0;
        if (guid == LEVEL_GUID) type = GraphEntity.LEVEL;
        else if (data != null) {
            type = data.getEntityType();
            gadget = this.gadgets.applyAsInt(data.getGadget().getBase().getGadget());
        } else gadget = this.gadgets.applyAsInt(template.id());
        var entity = new GraphEntity(guid, type, template, gadget);
        if (data != null) entity.apply(data.getComponentListList(), data.getPropertyListList());
        this.dress(entity);
        return entity;
    }

    private void dress(GraphEntity entity) {
        if (entity.getCreature() != 0)
            entity.setGadget(this.monsters.applyAsInt(entity.getCreature()));
    }

    /** Something in the scene was defeated by somebody. */
    public synchronized void defeated(int entityId, int killerId) {
        GraphEntity victim = null, killer = null;
        for (var entity : this.alive) {
            if (entity.getEntityId() == entityId) victim = entity;
            if (entity.getEntityId() == killerId) killer = entity;
        }
        if (victim == null || entityId == 0) return;
        this.disappear(victim, true, killer);
        this.pump();
    }

    // ---- What happens in the game ----

    /** The level is there: everything that belongs into it from the start is created. */
    public synchronized void start(long now) {
        if (this.started) return;
        this.started = true;
        this.now = this.begin = now;
        this.appear(this.level());
        for (var entity : List.copyOf(this.known.values()))
            if ((entity.isBorn() || this.isGrouped(entity.getGuid()))
                    && entity.getType() != GraphEntity.PLAYER
                    && entity.getType() != GraphEntity.LEVEL) this.appear(entity);
        this.pump();
    }

    /** A player who has arrived gets one of the player entities of the file and a figure. */
    public synchronized GraphEntity join(int uid, Vec position) {
        var character = this.characterOf(uid);
        if (character == null) return null;
        var player = character.getOwner();
        if (player.isOnField()) return player;
        player.setPosition(position);
        character.setPosition(position);
        this.appear(player);
        this.appear(character);
        this.raise(player, "WhenPlayerTeleportCompletes", player, player.getGuid());
        this.pump();
        return player;
    }

    public GraphEntity playerOf(int uid) {
        var character = this.characterOf(uid);
        return character == null ? null : character.getOwner();
    }

    /** The figure of a player. It may not be in the level yet. */
    public synchronized GraphEntity characterOf(int uid) {
        if (this.characters.containsKey(uid)) return this.characters.get(uid);
        var player =
                this.known.values().stream()
                        .filter(entity -> entity.getType() == GraphEntity.PLAYER)
                        .filter(entity -> !entity.isOnField() && entity.getUid() == 0)
                        .findFirst();
        if (player.isEmpty()) {
            this.report("the level has no place for another player");
            return null;
        }
        player.get().setUid(uid);
        if (player.get().getPlayerClass() == null) player.get().setPlayerClass(CHARACTER_TEMPLATE);
        this.showLayout(player.get(), this.firstLayout());
        var character = this.make(0, CHARACTER_TEMPLATE);
        if (character.getType() != GraphEntity.CHARACTER)
            character = new GraphEntity(0, GraphEntity.CHARACTER, CHARACTER_TEMPLATE, 0);
        character.setUid(uid);
        character.setOwner(player.get());
        this.characters.put(uid, character);
        return character;
    }

    /** Belongs to a group that is switched on. */
    private boolean isGrouped(int guid) {
        return this.activeGroups.stream()
                .anyMatch(id -> this.groups.get(id).getGuidListList().contains(guid));
    }

    void activateGroup(int id, boolean active) {
        var group = this.groups.get(id);
        if (group == null || !(active ? this.activeGroups.add(id) : this.activeGroups.remove(id)))
            return;
        for (int guid : group.getGuidListList())
            if (active) this.createKnown(guid, List.of());
            else if (!this.isGrouped(guid)) this.disappear(this.known.get(guid), false);
    }

    /** Where a player begins or comes back, or null when the level does not say it. */
    public synchronized _GraphPoint placeOf(int uid) {
        var character = this.characterOf(uid);
        if (character == null) return null;
        var player = character.getOwner();
        var last = player.getRevivePoints().peek();
        if (last != null && this.points.containsKey(last)) return this.points.get(last);
        var start = this.starts.get(player.getGuid());
        return start == null ? null : this.points.get(start);
    }

    /** Notices when figures go down and when they stand up again. */
    private void checkHealth() {
        for (var character : List.copyOf(this.characters.values())) {
            if (!character.isOnField()) continue;
            var attributes = this.host.attributes(character);
            boolean down = attributes[2] > 0 && attributes[1] <= 0;
            if (down == character.down) continue;
            character.down = down;
            var player = character.getOwner();
            if (down) {
                this.raise(character, "WhenTheCharacterIsDown", character, 0, null);
                this.raise(player, "WhenAllPlayerSCharactersAreDown", player, 0);
            } else {
                this.raise(character, "WhenCharacterRevives", character);
                this.raise(player, "WhenAllPlayerSCharactersAreRevived", player);
            }
        }
    }

    // The time of day in the level
    private float hours = 10;
    private int day;
    private float timeSpeed = 1;

    /** The time of day in the level. */
    public float hours() {
        return this.hours;
    }

    int day() {
        return this.day;
    }

    void setTime(float hours, float speed) {
        if (hours < this.hours) this.day++;
        this.hours = Math.max(0, hours) % 24;
        this.timeSpeed = Math.min(60, Math.max(0, speed));
        this.host.timeChanged(this.hours, this.timeSpeed);
    }

    float timeSpeed() {
        return this.timeSpeed;
    }

    private void runTime(long millis) {
        this.hours += millis / 1000f * this.timeSpeed / 60;
        if (this.hours < 24) return;
        this.hours %= 24;
        this.day++;
    }

    /** What the game has to know about an entity. */
    public synchronized _GraphEntityInfo describe(GraphEntity entity, int entityId) {
        return entity.describe(entityId, this.now, this.host.sceneTime());
    }

    public synchronized _GraphMoveInfo describeMotions(GraphEntity entity) {
        return entity.describeMotions(this.host.sceneTime());
    }

    private int firstLayout() {
        return this.layouts.isEmpty() ? 0 : this.layouts.get(0).getId();
    }

    /** A layout comes with the state every control has at first. */
    void showLayout(GraphEntity player, int id) {
        player.setLayout(id);
        player.getControls().clear();
        for (var layout : this.layouts)
            if (layout.getId() == id)
                layout.getControlListList()
                        .forEach(control -> player.getControls().put(control.getIndex(), control.getStatus()));
    }

    public synchronized void setIds(int uid, int player, int character) {
        var entity = this.characters.get(uid);
        if (entity == null) return;
        entity.setEntityId(character);
        entity.getOwner().setEntityId(player);
    }

    public GraphEntity level() {
        return this.known.get(LEVEL_GUID);
    }

    public synchronized void moved(int uid, Vec position, Vec rotation, long now) {
        var character = this.characters.get(uid);
        if (character == null) return;
        character.setPosition(position);
        character.setRotation(rotation);
        character.getOwner().setPosition(position);
        character.getOwner().setRotation(rotation);
        this.tick(now);
    }

    /** Has to be called several times a second. */
    public synchronized void tick(long now) {
        if (this.closed || !this.started) return;
        this.runTime(Math.max(0, now - this.now));
        this.now = Math.max(this.now, now);
        this.runMotions();
        this.runTimers();
        this.runClocks();
        this.checkTriggers();
        this.checkHealth();
        for (var entity : List.copyOf(this.alive)) this.statuses.tick(entity);
        this.pump();
    }

    /** A player has chosen something at an object. False when that is not possible there. */
    public synchronized boolean choose(int uid, int entityId, int option) {
        var character = this.characters.get(uid);
        var target =
                this.alive.stream().filter(entity -> entity.getEntityId() == entityId).findFirst();
        if (character == null
                || target.isEmpty()
                || !target.get().isActive(GraphEntity.OPTION)
                || !target.get().isPartActive(GraphEntity.OPTION, option)) return false;
        var entity = target.get();
        this.raise(
                entity,
                "WhenTabIsSelected",
                entity,
                entity.getGuid(),
                option,
                character,
                character.getGuid());
        this.pump();
        return true;
    }

    /** Somebody has read a text bubble to its end. */
    public synchronized void bubbleRead(int uid, int entityId, Reference bubble, int times) {
        var character = this.characters.get(uid);
        if (character == null) return;
        for (var entity : List.copyOf(this.alive))
            if (entityId != 0 && entity.getEntityId() == entityId)
                this.raise(entity, "WhenTextBubbleIsCompleted", entity, character, bubble, times);
        this.pump();
    }

    public synchronized void teleported(int uid) {
        var character = this.characters.get(uid);
        if (character == null) return;
        var player = character.getOwner();
        this.raise(player, "WhenPlayerTeleportCompletes", player, player.getGuid());
        this.pump();
    }

    /** Nothing runs any more after this. */
    public synchronized void close() {
        this.closed = true;
        this.events.clear();
        this.timers.clear();
    }

    public synchronized List<GraphEntity> entities() {
        return List.copyOf(this.alive);
    }

    // ---- What nodes do to the level ----

    void appear(GraphEntity entity) {
        if (this.alive.size() >= MAX_ENTITIES) {
            this.report("more than " + MAX_ENTITIES + " entities");
            return;
        }
        if (!this.alive.add(entity)) return;
        entity.setOnField(true);
        entity.graphs.clear();
        entity.getStatuses().clear();
        for (var mount : entity.getMounts())
            this.mount(entity, mount.getGraph(), mount.getVariableListList());
        entity.getVariables()
                .values()
                .forEach(variable -> variable.setValue(this.known(variable.getValue())));
        if (entity.getGadget() != 0) this.host.show(entity);
        entity.firstClocks().forEach(name -> this.startClock(entity, name));
        for (var device : entity.motionDevices())
            if (device.getIsActive()) this.startMotions(entity, device);
        this.raise(entity, "WhenEntityIsCreated", entity, entity.getGuid());
        var level = this.level();
        if (level != entity) this.raise(level, "WhenEntityIsCreated", entity, entity.getGuid());
        this.statuses.begin(entity);
    }

    /** Attaches a graph to an entity, which can only have it once. */
    void mount(GraphEntity entity, _GraphReference reference, List<_GraphVariable> own) {
        var graph = this.graphs.get(reference.getId());
        if (graph == null || entity.graphs.stream().anyMatch(old -> old.graph() == graph)) return;
        var variables = new HashMap<String, GraphVariable>();
        for (var variable : graph.variables())
            variables.put(variable.getKey(), GraphVariable.of(variable));
        for (var variable : own) variables.put(variable.getKey(), GraphVariable.of(variable));
        variables.values().forEach(variable -> variable.setValue(this.known(variable.getValue())));
        entity.graphs.add(new Instance(entity, graph, variables));
    }

    /** Takes the graphs away whose statuses have ended. */
    private void unmount(GraphEntity entity) {
        var needed = this.statuses.graphs(entity);
        entity.graphs.removeIf(
                instance ->
                        this.statuses.isStatusGraph(instance.graph().id())
                                && !needed.contains(instance.graph().id()));
    }

    void disappear(GraphEntity entity, boolean destroyed) {
        this.disappear(entity, destroyed, null);
    }

    private void disappear(GraphEntity entity, boolean destroyed, GraphEntity by) {
        if (entity == null
                || entity.getType() == GraphEntity.LEVEL
                || entity.getType() == GraphEntity.PLAYER
                || entity.getType() == GraphEntity.CHARACTER
                || !this.alive.remove(entity)) return;
        entity.setOnField(false);
        this.timers.removeIf(timer -> timer.entity == entity);
        var level = this.level();
        if (level != null) {
            if (destroyed)
                this.raise(
                        level,
                        "WhenEntityIsDestroyed",
                        entity,
                        entity.getGuid(),
                        entity.getPosition(),
                        entity.getRotation(),
                        entity.getType(),
                        entity.getFaction(),
                        by,
                        entity.getOwner(),
                        entity);
            this.raise(level, "WhenEntityIsRemovedDestroyed", entity.getGuid());
        }
        if (entity.getGadget() != 0) this.host.hide(entity);
    }

    /** Something new made from a template, at a place of its own. */
    GraphEntity create(Reference template, Vec position, Vec rotation, GraphEntity owner, List<Object> tags) {
        if (template.category() == 1 && !this.templates.containsKey(template.id())) return null;
        var entity = this.make(0, template);
        entity.setPosition(position);
        entity.setRotation(rotation);
        entity.setOwner(owner);
        tags.forEach(tag -> entity.getTags().add(GraphValues.integer(tag)));
        this.appear(entity);
        return entity.isOnField() ? entity : null;
    }

    GraphEntity byGuid(int guid) {
        var entity = this.known.get(guid);
        return entity != null && entity.isOnField() ? entity : null;
    }

    /** Creates an entity of the file that is not there yet or not any more. */
    void createKnown(int guid, List<Object> tags) {
        var entity = this.known.get(guid);
        if (entity == null
                || entity.getType() == GraphEntity.LEVEL
                || entity.getType() == GraphEntity.PLAYER) return;
        tags.forEach(tag -> entity.getTags().add(GraphValues.integer(tag)));
        this.appear(entity);
    }

    Set<GraphEntity> alive() {
        return this.alive;
    }

    GraphEntity character(GraphEntity player) {
        return player == null ? null : this.characters.get(player.getUid());
    }

    _GraphPoint point(int id) {
        return this.points.get(id);
    }

    Collection<_GraphPoint> points() {
        return this.points.values();
    }

    int elapsedSeconds() {
        return (int) ((this.now - this.begin) / 1000);
    }

    void settle() {
        if (this.settled) return;
        this.settled = true;
        for (var entity : this.known.values())
            entity.setFactionResult(
                    this.factionCounters.getOrDefault(
                            "FactionSettlementSuccessStatus" + entity.getFaction(), 4100));
        this.host.settle();
    }

    /** Sets a value of an entity and tells everybody who wants to know. */
    void setVariable(GraphEntity entity, String name, Object value, boolean event) {
        if (entity == null) return;
        var variable = entity.getVariables().get(name);
        if (variable == null) {
            this.report("no custom value \"" + name + "\" on " + entity);
            return;
        }
        var before = variable.getValue();
        variable.setValue(value == null ? GraphValues.initial(variable.getType()) : value);
        if (GraphValues.same(before, variable.getValue()) && !(value instanceof Collection<?>)) return;
        this.host.valueChanged(entity, variable);
        if (event)
            this.raise(
                    entity,
                    "WhenCustomVariableChanges",
                    entity,
                    entity.getGuid(),
                    name,
                    before,
                    variable.getValue());
    }

    void startTimer(GraphEntity entity, String name, boolean loop, List<Object> sequence, int context) {
        if (entity == null || !entity.isOnField()) return;
        this.stopTimer(entity, name);
        var times = sequence.stream().map(GraphValues::decimal).map(t -> Math.max(0, t)).toList();
        if (times.isEmpty() || (loop && times.get(times.size() - 1) < SHORTEST_TIMER)) return;
        var timer = new Timer(entity, name, loop, times, context);
        timer.started = this.now;
        this.timers.add(timer);
    }

    void stopTimer(GraphEntity entity, String name) {
        this.timers.removeIf(timer -> timer.entity == entity && timer.name.equals(name));
    }

    void pauseTimer(GraphEntity entity, String name, boolean pause) {
        for (var timer : this.timers) {
            if (timer.entity != entity || !timer.name.equals(name)) continue;
            if (pause && timer.paused == 0) timer.paused = this.now;
            else if (!pause && timer.paused > 0) {
                timer.started += this.now - timer.paused;
                timer.paused = 0;
            }
        }
    }

    /** The time of the last tick. */
    public long now() {
        return this.now;
    }

    /** A motion with the same name takes the place of the one before. */
    void startMotion(GraphMotion motion) {
        var entity = motion.getEntity();
        if (!entity.isOnField() || entity.getType() != GraphEntity.OBJECT) return;
        entity.getMotions().put(motion.getName(), motion);
        this.host.motionChanged(motion);
    }

    void startMotions(GraphEntity entity, _GraphMotionDevice device) {
        for (var kind : device.getKindListList()) {
            var motion = this.motion(entity, device.getName(), kind);
            if (motion != null) this.startMotion(motion);
        }
    }

    private GraphMotion motion(GraphEntity entity, String name, _GraphMotionKind kind) {
        if (kind.hasPath()) {
            var path = this.paths.get(kind.getPath().getPath());
            return path == null ? null : GraphMotion.along(entity, name, path, this.now);
        }
        if (kind.hasRotate())
            return GraphMotion.rotation(
                    entity,
                    name,
                    kind.getRotate().getSeconds(),
                    kind.getRotate().getSpeed(),
                    GraphValues.vector(kind.getRotate().getAxis()),
                    this.now);
        if (kind.hasToRotation())
            return GraphMotion.toRotation(
                    entity,
                    name,
                    kind.getToRotation().getSeconds(),
                    GraphValues.vector(kind.getToRotation().getRotation()),
                    this.now);
        if (kind.hasToPoint()) return this.toPoint(entity, name, kind.getToPoint());
        return GraphMotion.linear(
                entity,
                name,
                kind.getStraight().getSeconds(),
                GraphValues.vector(kind.getStraight().getVelocity()),
                this.now);
    }

    private static final int AT_ONCE = 5500, GIVEN_TIME = 5601;

    GraphMotion toPoint(GraphEntity entity, String name, _GraphToPointKind kind) {
        var goal = GraphValues.vector(kind.getPosition());
        float seconds = 0;
        if (kind.getWay() != AT_ONCE) {
            if (kind.getGiven() == GIVEN_TIME) seconds = kind.getSeconds();
            else if (kind.getSpeed() > 0)
                seconds = goal.minus(entity.getPosition()).length() / kind.getSpeed();
        }
        return GraphMotion.toPoint(
                entity,
                name,
                seconds,
                goal,
                kind.getKeepsRotation() ? null : GraphValues.vector(kind.getRotation()),
                this.now);
    }

    void stopMotion(GraphMotion motion) {
        motion.pause(this.now);
        this.endMotion(motion);
    }

    private void endMotion(GraphMotion motion) {
        var entity = motion.getEntity();
        motion.stop();
        entity.getMotions().remove(motion.getName(), motion);
        this.host.motionChanged(motion);
        this.raise(
                entity,
                "WhenBasicMotionDeviceStops",
                entity,
                entity.getGuid(),
                motion.getName());
    }

    private void runMotions() {
        for (var entity : List.copyOf(this.alive)) {
            if (entity.getMotions().isEmpty()) continue;
            var ended =
                    entity.getMotions().values().stream()
                            .filter(motion -> motion.advance(this.now))
                            .toList();
            this.host.moved(entity);
            for (var motion : List.copyOf(entity.getMotions().values()))
                for (int point : motion.getReached())
                    this.raise(
                            entity,
                            "WhenPathReachesWaypoint",
                            entity,
                            entity.getGuid(),
                            motion.getName(),
                            motion.getPath().id(),
                            point);
            ended.forEach(this::endMotion);
        }
    }

    void startClock(GraphEntity entity, String name) {
        var timer = this.clocks.get(name);
        if (timer == null || !entity.isOnField()) return;
        var clock = new GraphClock(entity, timer, this.now);
        entity.getClocks().put(name, clock);
        this.host.clockChanged(clock);
    }

    private void runClocks() {
        for (var entity : List.copyOf(this.alive))
            for (var clock : entity.getClocks().values()) {
                if (!clock.isOver(this.now)) continue;
                clock.stop(this.now);
                this.host.clockChanged(clock);
                this.raise(
                        entity,
                        "WhenGlobalTimerIsTriggered",
                        entity,
                        entity.getGuid(),
                        clock.getName());
            }
    }

    private void runTimers() {
        for (var timer : List.copyOf(this.timers)) {
            if (timer.paused > 0 || timer.due() > this.now) continue;
            // One step at a time: a server that was slow does not have to catch up at once.
            this.raise(
                    timer.entity,
                    "WhenTimerIsTriggered",
                    timer.entity,
                    timer.entity.getGuid(),
                    timer.name,
                    timer.next,
                    timer.round + 1,
                    timer.context);
            if (++timer.next < timer.sequence.size()) continue;
            if (!timer.loop) {
                this.timers.remove(timer);
                continue;
            }
            timer.started += (long) (timer.sequence.get(timer.next - 1) * 1000);
            timer.next = 0;
            timer.round++;
        }
    }

    private void checkTriggers() {
        for (var entity : List.copyOf(this.alive)) {
            for (var trigger : entity.triggers()) {
                boolean active =
                        entity.isActive(GraphEntity.TRIGGER)
                                && entity.isPartActive(GraphEntity.TRIGGER, trigger.getIndex());
                var inside =
                        entity.inside.computeIfAbsent(
                                trigger.getIndex(), index -> new LinkedHashSet<>());
                for (var other : List.copyOf(this.alive)) {
                    if (other == entity || !counts(trigger, other)) continue;
                    boolean is =
                            active && entity.contains(trigger.getAreaListList(), other.getPosition());
                    if (is ? !inside.add(other) : !inside.remove(other)) continue;
                    this.raise(
                            entity,
                            is ? "WhenEnteringCollisionTrigger" : "WhenExitingCollisionTrigger",
                            other,
                            other.getGuid(),
                            entity,
                            entity.getGuid(),
                            trigger.getIndex());
                }
                inside.removeIf(other -> !other.isOnField());
            }
        }
    }

    private static boolean counts(_GraphTrigger trigger, GraphEntity entity) {
        int kind =
                switch (entity.getType()) {
                    case GraphEntity.CHARACTER -> 0;
                    // An object only sets off a trigger with a part of its own for that
                    case GraphEntity.OBJECT -> entity.isTriggerSource() ? 1 : -1;
                    case GraphEntity.CREATION -> 2;
                    default -> -1;
                };
        return kind >= 0 && !trigger.getIgnoredKindListList().contains(kind);
    }

    // ---- Events and nodes ----

    /** Something has happened to this entity; its graphs run as soon as those before are done. */
    void raise(GraphEntity entity, String name, Object... outputs) {
        this.events.add(new Event(entity, name, outputs));
    }

    private void pump() {
        if (this.running) return;
        this.running = true;
        this.steps = 0;
        try {
            for (Event event; (event = this.events.poll()) != null; ) {
                if (event.name().equals(UNMOUNT)) this.unmount(event.entity());
                for (var instance : List.copyOf(event.entity().graphs))
                    for (var node : instance.graph().nodes().values()) {
                        if (this.closed) return;
                        if (node.name().equals(event.name())) this.run(instance, node, event);
                    }
            }
        } catch (TooManySteps | StackOverflowError e) {
            this.events.clear();
            this.report("the logic goes round in circles and was stopped");
        } finally {
            this.running = false;
        }
    }

    private void run(Instance instance, Node node, Event event) {
        var frame = new Frame(instance, event);
        var call = new GraphCall(this, frame, node);
        for (int pin = 0; pin < event.outputs().length; pin++) call.set(pin, event.outputs()[pin]);
        frame.done.put(node.index(), call);
        this.follow(frame, node, 0);
    }

    void follow(Frame frame, Node node, int pin) {
        while (true) {
            var targets = node.flows().getOrDefault(pin, List.of());
            if (targets.isEmpty()) return;
            for (var target : targets.subList(0, targets.size() - 1)) {
                var next = frame.instance.graph().nodes().get(target.node());
                if (next != null && this.execute(frame, next, target.pin()))
                    this.follow(frame, next, 0);
            }
            // The last line needs no way back, so long chains do not pile up.
            var last = targets.get(targets.size() - 1);
            node = frame.instance.graph().nodes().get(last.node());
            if (node == null || !this.execute(frame, node, last.pin())) return;
            pin = 0;
        }
    }

    /** True when it goes on at the first output. */
    private boolean execute(Frame frame, Node node, int pin) {
        this.step();
        if (pin == 1) {
            frame.broken.add(node.index());
            return false;
        }
        frame.worked = new HashMap<>();
        var call = new GraphCall(this, frame, node);
        frame.done.put(node.index(), call);
        var action = GraphNodes.action(node.name());
        if (action == null) {
            this.report("the node " + node.name() + " does nothing yet");
            return true;
        }
        try {
            return action.run(call);
        } catch (TooManySteps e) {
            throw e;
        } catch (RuntimeException e) {
            this.report("the node " + node.name() + " failed: " + e);
            return true;
        }
    }

    Object input(Frame frame, Node node, int pin) {
        var input = node.inputs().get(pin);
        if (input == null) return null;
        var source = frame.instance.graph().nodes().get(input.node());
        if (input.node() == 0 || source == null) return this.known(GraphValues.copy(input.value()));
        var call = frame.done.get(source.index());
        if (call == null) call = frame.worked.get(source.index());
        if (call == null) {
            this.step();
            call = new GraphCall(this, frame, source);
            frame.worked.put(source.index(), call);
            var data = GraphNodes.data(source.name());
            if (data == null) {
                if (GraphNodes.action(source.name()) == null)
                    this.report("the node " + source.name() + " has no value yet");
            } else
                try {
                    data.work(call);
                } catch (TooManySteps e) {
                    throw e;
                } catch (RuntimeException e) {
                    this.report("the node " + source.name() + " failed: " + e);
                }
        }
        return call.output(input.pin());
    }

    /** Entities stand in the file as numbers. */
    private Object known(Object value) {
        if (value instanceof EntityNumber number) return this.known.get(number.guid());
        if (value instanceof List<?> list && list.stream().anyMatch(EntityNumber.class::isInstance))
            return new ArrayList<Object>(list.stream().map(this::known).toList());
        return value;
    }

    private void step() {
        if (++this.steps > MAX_STEPS) throw new TooManySteps();
    }

    /** Every problem is only worth one line, however often it happens. */
    void report(String problem) {
        if (this.reported.size() < 100 && this.reported.add(problem))
            Grasscutter.getLogger().info("[Wonderland logic] {}", problem);
    }

    private static final class TooManySteps extends RuntimeException {
        TooManySteps() {
            super(null, null, false, false);
        }
    }
}
