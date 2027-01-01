package emu.grasscutter.game.beyond.graph;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.beyond.graph.GraphValues.*;
import emu.grasscutter.net.proto.BeyondGraph.*;
import java.util.*;
import org.junit.jupiter.api.*;

final class GraphMachineTest {
    private static final int SIGN = 77;
    private static final int GRAPH = 500;

    private static final class Log implements GraphHost {
        final List<String> lines = new ArrayList<>();
        boolean settled;
        float health = 100;

        @Override
        public float[] attributes(GraphEntity entity) {
            return new float[] {20, this.health, 100, 9, 8, 7, 6};
        }

        @Override
        public void healthChanged(GraphEntity entity, float health) {
            this.health = health;
            this.lines.add("health " + health);
        }


        @Override
        public void show(GraphEntity entity) {
            entity.setEntityId(1000 + entity.getGuid());
            this.lines.add("show " + entity.getGadget());
        }

        @Override
        public void hide(GraphEntity entity) {
            this.lines.add("hide " + entity.getGadget());
        }

        @Override
        public void changed(GraphEntity entity) {}

        @Override
        public void effectChanged(GraphEntity entity, _GraphEffect effect, boolean added) {
            this.lines.add((added ? "effect " : "no effect ") + effect.getId() + " " + effect.getAsset().getId());
        }

        @Override
        public void statusChanged(GraphStatus status, StatusChange change) {
            this.lines.add(change + " " + status.getKind().id() + " " + status.getStacks().size());
        }

        @Override
        public void soundChanged(GraphEntity entity, _GraphSoundInfo sound, boolean removed) {
            this.lines.add((removed ? "no sound " : "sound ") + sound.getSound().getAsset() + " " + sound.getSound().getVolume() + " " + sound.getIsPaused());
        }

        @Override
        public void valueChanged(GraphEntity entity, GraphVariable variable) {
            this.lines.add(variable.getName() + "=" + GraphValues.text(variable.getValue()));
        }

        @Override
        public void switched(GraphEntity entity, int component, int index, boolean active) {
            this.lines.add("switch " + component + " " + index + " " + active);
        }

        @Override
        public void componentSwitched(GraphEntity entity, int component, boolean active) {}

        @Override
        public void layoutChanged(GraphEntity player) {}

        @Override
        public void clockChanged(GraphClock clock) {}

        @Override
        public void motionChanged(GraphMotion motion) {}

        @Override
        public void moved(GraphEntity entity) {}

        @Override
        public void controlChanged(GraphEntity player, int control, int status) {}

        @Override
        public void teleport(GraphEntity player, Vec position, Vec rotation) {
            this.lines.add("teleport " + GraphValues.text(position));
        }

        @Override
        public String nickname(GraphEntity player) {
            return "Somebody";
        }

        @Override
        public void settle() {
            this.settled = true;
        }

        @Override
        public void print(String text) {
            this.lines.add(text);
        }
    }

    /** Builds a graph; nodes get their numbers in the order they are added. */
    private static final class Draft {
        final List<_GraphNode.Builder> nodes = new ArrayList<>();
        /** A global timer that starts together with the sign. */
        String clock;
        /** The sign belongs to a group that is not there from the start. */
        boolean waits;
        boolean nameplate;
        /** What moves the sign. */
        _GraphMotionDevice device;
        /** What else stands around. */
        final List<_GraphEntity> others = new ArrayList<>();
        final List<_GraphConfig> configs = new ArrayList<>();

        void status(int id, _GraphStatus.Builder status) {
            this.configs.add(
                    _GraphConfig.newBuilder()
                            .setId(id)
                            .setData(_GraphConfigData.newBuilder().setType(1).setStatus(status))
                            .build());
        }

        int node(String name) {
            int id =
                    GraphNodeTable.all().values().stream()
                            .filter(kind -> kind.name().equals(name))
                            .mapToInt(kind -> kind.ids().get(0))
                            .findFirst()
                            .orElseGet(
                                    () -> {
                                        int next = GraphNodeTable.all().size() + 1000;
                                        GraphNodeTable.all()
                                                .put(
                                                        next,
                                                        new GraphNodeTable.Kind(
                                                                name, List.of(next)));
                                        return next;
                                    });
            this.nodes.add(
                    _GraphNode.newBuilder()
                            .setIndex(this.nodes.size() + 1)
                            .setKind(_GraphReference.newBuilder().setId(id)));
            return this.nodes.size();
        }

        int ownNode(int id) {
            this.nodes.add(
                    _GraphNode.newBuilder()
                            .setIndex(this.nodes.size() + 1)
                            .setKind(_GraphReference.newBuilder().setCategory(1).setId(id)));
            return this.nodes.size();
        }

        Draft put(int node, int pin, int type, Object value) {
            this.nodes
                    .get(node - 1)
                    .addInputList(
                            _GraphInput.newBuilder()
                                    .setPin(pin)
                                    .setValue(GraphValues.write(type, value)));
            return this;
        }

        Draft wire(int from, int out, int to, int in) {
            this.nodes
                    .get(to - 1)
                    .addInputList(
                            _GraphInput.newBuilder()
                                    .setPin(in)
                                    .setSourceNode(from)
                                    .setSourcePin(out));
            return this;
        }

        Draft then(int from, int out, int... to) {
            var flow = _GraphFlow.newBuilder().setPin(out);
            for (int node : to) flow.addTargetList(_GraphTarget.newBuilder().setNode(node));
            this.nodes.get(from - 1).addFlowList(flow);
            return this;
        }

        int print(int from, int out) {
            int print = this.node("PrintString");
            this.wire(from, out, print, 0);
            return print;
        }
    }

    private final Log log = new Log();

    @BeforeEach
    void table() {
        GraphNodeTable.use(new HashMap<>());
    }

    @AfterEach
    void forget() {
        GraphNodeTable.use(null);
    }

    private static final int SEND = 1610612737, WAIT = 1610612738;

    private static _GraphOwnNode ownNode(int kind, int id) {
        var number = _GraphPin.newBuilder().setType(_GraphType.newBuilder().setType(3));
        return _GraphOwnNode.newBuilder()
                .setKind(kind)
                .setId(id)
                .addInputList(number)
                .addInputList(number)
                .setDetail(
                        _GraphOwnNodeDetail.newBuilder()
                                .setSignal(_GraphSignal.newBuilder().setName("bell")))
                .build();
    }

    private static _GraphProperty mount() {
        return _GraphProperty.newBuilder()
                .setType(3)
                .setMounts(
                        _GraphMounts.newBuilder()
                                .addMountList(
                                        _GraphMount.newBuilder()
                                                .setGraph(
                                                        _GraphReference.newBuilder()
                                                                .setCategory(1)
                                                                .setId(GRAPH))))
                .build();
    }

    private static _GraphEntityComponent component(_GraphComponent.Builder data) {
        return _GraphEntityComponent.newBuilder()
                .setType(data.getType())
                .setData(data.setIsActive(true))
                .build();
    }

    private static _GraphPathPoint point(int id, float x, float y, float seconds) {
        return _GraphPathPoint.newBuilder()
                .setId(id)
                .setPosition(GraphValues.vector(new Vec(x, y, 0)))
                .setSeconds(seconds)
                .setType(900)
                .setIsReported(true)
                .build();
    }

    private static _GraphMotionDevice device(boolean active) {
        return _GraphMotionDevice.newBuilder()
                .setName("lift")
                .setIsActive(active)
                .addKindList(
                        _GraphMotionKind.newBuilder()
                                .setType(2)
                                .setPath(_GraphPathKind.newBuilder().setPath(1)))
                .build();
    }

    private static GraphEntity moving(GraphMachine machine) {
        return machine.entities().stream()
                .filter(entity -> !entity.getMotions().isEmpty())
                .findFirst()
                .orElseThrow();
    }

    /** A level with a sign and one player; the graph hangs on the level or on the sign. */
    private GraphMachine level(Draft draft, boolean onSign) {
        var graph = _Graph.newBuilder().setId(GRAPH);
        draft.nodes.forEach(graph::addNodeList);
        graph.addVariableList(
                _GraphVariable.newBuilder().setKey("count").setValue(GraphValues.write(3, 5)));
        var level = _GraphEntity.newBuilder().setGuid(GraphMachine.LEVEL_GUID);
        var points = _GraphVariable.newBuilder().setKey("points").setValue(GraphValues.write(3, 0));
        level.addComponentList(
                component(
                        _GraphComponent.newBuilder()
                                .setType(1)
                                .setCustomValues(
                                        _GraphCustomValues.newBuilder().addValueList(points))));
        var area =
                _GraphArea.newBuilder()
                        .setBox(
                                _GraphBox.newBuilder()
                                        .setSize(GraphValues.vector(new Vec(4, 4, 4))));
        var sign =
                _GraphEntity.newBuilder()
                        .setGuid(SIGN)
                        .setTemplate(_GraphReference.newBuilder().setId(20001225))
                        .addComponentList(
                                component(
                                        _GraphComponent.newBuilder()
                                                .setType(17)
                                                .setOptions(
                                                        _GraphOptions.newBuilder()
                                                                .addOptionList(
                                                                        _GraphOption.newBuilder()
                                                                                .setIndex(1)
                                                                                .setIsActive(
                                                                                        true)))))
                        .addComponentList(
                                component(
                                        _GraphComponent.newBuilder()
                                                .setType(5)
                                                .setTriggers(
                                                        _GraphTriggers.newBuilder()
                                                                .addTriggerList(
                                                                        _GraphTrigger.newBuilder()
                                                                                .setIndex(1)
                                                                                .setIsActive(true)
                                                                                .addIgnoredKindList(
                                                                                        2)
                                                                                .addAreaList(
                                                                                        area)))))
                        .addPropertyList(
                                _GraphProperty.newBuilder()
                                        .setType(1)
                                        .setDeployment(
                                                _GraphDeployment.newBuilder()
                                                        .setPosition(
                                                                GraphValues.vector(
                                                                        new Vec(10, 0, 0)))
                                                        .setScale(
                                                                GraphValues.vector(
                                                                        new Vec(1, 1, 1)))));
        if (draft.clock != null)
            sign.addComponentList(
                    component(
                            _GraphComponent.newBuilder()
                                    .setType(GraphEntity.CLOCKS)
                                    .setCountDowns(
                                            _GraphCountDowns.newBuilder().addNameList(draft.clock))));
        if (draft.nameplate)
            sign.addComponentList(
                    component(
                            _GraphComponent.newBuilder()
                                    .setType(GraphEntity.NAMEPLATE)
                                    .setNameplates(
                                            _GraphNameplates.newBuilder()
                                                    .addNameplateList(
                                                            _GraphLabel.newBuilder()
                                                                    .setIndex(1)
                                                                    .setIsActive(true)
                                                                    .setKind(
                                                                            _GraphReference.newBuilder()
                                                                                    .setCategory(1)
                                                                                    .setId(77))))));
        if (draft.device != null)
            sign.addComponentList(
                    component(
                            _GraphComponent.newBuilder()
                                    .setType(GraphEntity.MOTION)
                                    .setMotions(
                                            _GraphMotions.newBuilder()
                                                    .addDeviceList(draft.device))));
        (onSign ? sign : level).addPropertyList(mount());
        var file =
                _GraphLevelFile.newBuilder()
                        .setLogic(
                                _GraphCollection.newBuilder()
                                        .addGraphList(graph)
                                        .addOwnNodeList(ownNode(4, SEND))
                                        .addOwnNodeList(ownNode(5, WAIT)))
                        .setData(
                                _GraphLevelData.newBuilder()
                                        .addAllConfigList(draft.configs)
                                        .addPathList(
                                                _GraphPath.newBuilder()
                                                        .setId(1)
                                                        .setType(1001)
                                                        .addPointList(point(0, 0, 0, 0))
                                                        .addPointList(point(1, 0, 4, 2))
                                                        .addPointList(point(2, 4, 4, 2)))
                                        .addGlobalTimerList(
                                                _GraphGlobalTimer.newBuilder()
                                                        .setName("round")
                                                        .setSeconds(5)
                                                        .setType(1))
                                        .addTemplateList(
                                                _GraphTemplate.newBuilder()
                                                        .setId(9)
                                                        .setData(
                                                                _GraphTemplateData.newBuilder()
                                                                        .setEntityType(
                                                                                GraphEntity
                                                                                        .PLAYER)))
                                        .addPointList(
                                                _GraphPoint.newBuilder()
                                                        .setId(3)
                                                        .setPosition(
                                                                GraphValues.vector(new Vec(1, 2, 3))))
                                        .addPointList(_GraphPoint.newBuilder().setId(4))
                                        .setStarts(
                                                _GraphStarts.newBuilder()
                                                        .setActive(1)
                                                        .addStartList(
                                                                _GraphStart.newBuilder()
                                                                        .setId(1)
                                                                        .setPoint(3)
                                                                        .addPlayerGuidList(
                                                                                GraphMachine
                                                                                        .FIRST_PLAYER_GUID)))
                                        .addGroupList(
                                                _GraphGroup.newBuilder()
                                                        .setId(2)
                                                        .setIsActive(!draft.waits)
                                                        .addGuidList(SIGN))
                                        .addEntityList(level)
                                        .addEntityList(sign)
                                        .addAllEntityList(draft.others)
                                        .addEntityList(
                                                _GraphEntity.newBuilder()
                                                        .setGuid(GraphMachine.FIRST_PLAYER_GUID)
                                                        .setTemplate(
                                                                _GraphReference.newBuilder()
                                                                        .setCategory(1)
                                                                        .setId(9))))
                        .build();
        return new GraphMachine(
                file, this.log, id -> id == 20001225 ? 80900225 : 0, kind -> kind + 1);
    }

    @Test
    void theLevelStartsAndALoopCounts() {
        var d = new Draft();
        int created = d.node("WhenEntityIsCreated");
        int same = d.node("Equal");
        int branch = d.node("DoubleBranch");
        int loop = d.node("FiniteLoop");
        int text = d.print(loop, 0);
        int stop = d.node("BreakLoop");
        int four = d.node("Equal");
        int inner = d.node("DoubleBranch");
        int done = d.node("PrintString");
        d.wire(created, 1, same, 0).put(same, 1, 2, GraphMachine.LEVEL_GUID);
        d.wire(same, 0, branch, 0).then(created, 0, branch).then(branch, 0, loop);
        d.put(loop, 0, 3, 2).put(loop, 1, 3, 100).then(loop, 0, text, inner).then(loop, 1, done);
        d.wire(loop, 0, four, 0).put(four, 1, 3, 4).wire(four, 0, inner, 0).then(inner, 0, stop);
        d.nodes.get(stop - 1)
                .addFlowList(
                        _GraphFlow.newBuilder()
                                .addTargetList(
                                        _GraphTarget.newBuilder().setNode(loop).setPin(1)));
        d.put(done, 0, 6, "done");
        this.level(d, false).start(0);
        assertEquals(List.of("show 80900225", "2", "3", "4", "done"), this.log.lines);
    }

    @Test
    void anAnswerAtTheSignGivesAPointAndEndsTheGame() {
        var d = new Draft();
        int chosen = d.node("WhenTabIsSelected");
        int level = d.node("QueryEntityByGUID");
        int points = d.node("GetCustomVariable");
        int sum = d.node("Addition");
        int set = d.node("SetCustomVariable");
        int off = d.node("ActivateDisableTab");
        int end = d.node("SettleStage");
        d.put(level, 0, 2, GraphMachine.LEVEL_GUID);
        d.wire(level, 0, points, 0).put(points, 1, 6, "points");
        d.wire(points, 0, sum, 0).wire(chosen, 2, sum, 1);
        d.wire(level, 0, set, 0).put(set, 1, 6, "points").wire(sum, 0, set, 2);
        d.wire(chosen, 0, off, 0).wire(chosen, 2, off, 1).put(off, 2, 4, false);
        d.then(chosen, 0, set).then(set, 0, off).then(off, 0, end);
        var machine = this.level(d, true);
        machine.start(0);
        assertFalse(machine.choose(1, 1000 + SIGN, 1), "nobody is there yet");
        assertNotNull(machine.join(1, Vec.ZERO));
        assertNull(machine.join(2, Vec.ZERO), "there is only one place");
        assertFalse(machine.choose(1, 1000 + SIGN, 2), "no such option");
        assertTrue(machine.choose(1, 1000 + SIGN, 1));
        assertEquals(List.of("show 80900225", "points=1", "switch 17 1 false"), this.log.lines);
        assertTrue(this.log.settled);
        assertFalse(machine.choose(1, 1000 + SIGN, 1), "it is switched off now");
    }

    @Test
    void theAreaAroundTheSignNoticesWhoComesAndGoes() {
        var d = new Draft();
        int enter = d.node("WhenEnteringCollisionTrigger");
        int in = d.node("PrintString");
        int leave = d.node("WhenExitingCollisionTrigger");
        int out = d.node("PrintString");
        d.put(in, 0, 6, "in").then(enter, 0, in);
        d.put(out, 0, 6, "out").then(leave, 0, out);
        var machine = this.level(d, true);
        machine.start(0);
        machine.join(1, Vec.ZERO);
        machine.moved(1, new Vec(7, 0, 0), Vec.ZERO, 200);
        machine.moved(1, new Vec(9, 1, 1), Vec.ZERO, 400);
        machine.moved(1, new Vec(11, 1, 1), Vec.ZERO, 600);
        machine.moved(1, new Vec(11, 3, 1), Vec.ZERO, 800);
        assertEquals(List.of("show 80900225", "in", "out"), this.log.lines);
    }

    @Test
    void anObjectSetsOffATriggerOnlyWithAPartForThat() {
        for (boolean source : new boolean[] {false, true}) {
            var crate =
                    _GraphEntity.newBuilder()
                            .setGuid(SIGN + 50)
                            .setTemplate(_GraphReference.newBuilder().setId(5))
                            .addPropertyList(
                                    _GraphProperty.newBuilder()
                                            .setType(1)
                                            .setDeployment(
                                                    _GraphDeployment.newBuilder()
                                                            .setPosition(
                                                                    GraphValues.vector(
                                                                            new Vec(10, 1, 0)))));
            if (source)
                crate.addComponentList(
                        component(
                                _GraphComponent.newBuilder()
                                        .setType(GraphEntity.TRIGGER_SOURCE)
                                        .setIsActive(true)));
            var d = new Draft();
            d.others.add(crate.build());
            int enter = d.node("WhenEnteringCollisionTrigger");
            int in = d.node("PrintString");
            d.put(in, 0, 6, "in").then(enter, 0, in);
            this.log.lines.clear();
            var machine = this.level(d, true);
            machine.start(0);
            machine.tick(200);
            assertEquals(source, this.log.lines.contains("in"));
        }
    }

    @Test
    void effectsAndSoundsCanBeAddedAndTakenAway() {
        var d = new Draft();
        int created = d.node("WhenEntityIsCreated");
        int self = d.node("GetSelfEntity");
        int once = d.node("PlayTimedEffects");
        int stays = d.node("MountLoopingSpecialEffect");
        int clear = d.node("ClearLoopingSpecialEffect");
        int sound = d.node("AddSoundEffectPlayer");
        int pause = d.node("StartPauseSpecifiedSoundEffectPlayer");
        int louder = d.node("AdjustSpecifiedSoundEffectPlayer");
        int close = d.node("CloseSpecifiedSoundEffectPlayer");
        d.wire(self, 0, once, 1).put(once, 0, 20, new GraphValues.Reference(0, 5));
        d.wire(self, 0, stays, 1).put(stays, 0, 20, new GraphValues.Reference(0, 6));
        d.wire(self, 0, clear, 1).wire(stays, 0, clear, 0);
        d.wire(self, 0, sound, 0).put(sound, 1, 3, 40).put(sound, 2, 3, 80);
        for (int node : new int[] {pause, louder, close})
            d.wire(self, 0, node, 0).wire(sound, 0, node, 1);
        d.put(louder, 2, 3, 100).put(louder, 3, 5, 1f);
        d.then(created, 0, once).then(once, 0, stays).then(stays, 0, clear).then(clear, 0, sound);
        d.then(sound, 0, pause).then(pause, 0, louder).then(louder, 0, close);
        var machine = this.level(d, true);
        machine.start(0);
        assertEquals(
                List.of(
                        "show 80900225",
                        "effect 1 5",
                        "effect 2 6",
                        "no effect 2 6",
                        "sound 40 80 false",
                        "sound 40 80 true",
                        "sound 40 100 true",
                        "no sound 40 100 true"),
                this.log.lines);
        for (var entity : machine.entities()) {
            assertTrue(entity.getEffects().isEmpty());
            assertTrue(entity.getSounds().isEmpty());
        }
    }

    private static GraphValues.Reference config(int id) {
        return new GraphValues.Reference(1, id);
    }

    private static int addStatus(Draft d, int self, int status, int stacks) {
        int add = d.node("AddUnitStatus");
        d.wire(self, 0, add, 0).wire(self, 0, add, 1);
        d.put(add, 2, 20, config(status)).put(add, 3, 3, stacks);
        return add;
    }

    @Test
    void unitStatusesPileUpAndEndTogether() {
        var d = new Draft();
        d.status(
                50,
                _GraphStatus.newBuilder()
                        .setDuration(2)
                        .setSharesDuration(true)
                        .setAddedDuration(1)
                        .setMaxStacks(3)
                        .setGraph(_GraphReference.newBuilder().setCategory(1).setId(999)));
        d.status(
                51,
                _GraphStatus.newBuilder()
                        .setDuration(9)
                        .setMaxStacks(1)
                        .addYieldList(_GraphReference.newBuilder().setCategory(1).setId(50)));
        d.status(
                52,
                _GraphStatus.newBuilder()
                        .setIsInfinite(true)
                        .setMaxStacks(1)
                        .addReplaceList(_GraphReference.newBuilder().setCategory(1).setId(50)));
        int created = d.node("WhenEntityIsCreated");
        int self = d.node("GetSelfEntity");
        int last = created;
        for (int[] one : new int[][] {{50, 2}, {50, 2}, {50, 1}, {51, 1}, {99, 1}}) {
            int add = addStatus(d, self, one[0], one[1]);
            int result = d.print(add, 0);
            d.then(last, 0, add).then(add, 0, result);
            last = result;
        }
        int ends = d.node("WhenUnitStatusEnds");
        int reason = d.print(ends, 8);
        int next = addStatus(d, self, 50, 1);
        int other = addStatus(d, self, 52, 1);
        int again = d.node("DoubleBranch");
        int same = d.node("Equal");
        d.wire(ends, 8, same, 0).put(same, 1, 14, 1507).wire(same, 0, again, 0);
        d.then(ends, 0, reason).then(reason, 0, again).then(again, 0, next).then(next, 0, other);
        var machine = this.level(d, true);
        machine.start(0);
        machine.tick(2900);
        assertEquals(
                List.of(
                        "show 80900225",
                        "ADDED 50 2",
                        "1504",
                        "CHANGED 50 3",
                        "1505",
                        "1503",
                        "1501",
                        "1500"),
                this.log.lines);
        this.log.lines.clear();
        machine.tick(3000);
        assertEquals(
                List.of("ENDED 50 0", "1507", "ADDED 50 1", "ENDED 50 1", "ADDED 52 1", "1506"),
                this.log.lines);
        machine.tick(1_000_000);
        assertEquals(6, this.log.lines.size());
    }

    @Test
    void theStacksOfAUnitStatusCanEndOneByOne() {
        var d = new Draft();
        d.status(50, _GraphStatus.newBuilder().setDuration(2).setMaxStacks(5));
        int created = d.node("WhenEntityIsCreated");
        int self = d.node("GetSelfEntity");
        int first = addStatus(d, self, 50, 1);
        int start = d.node("StartTimer");
        int rings = d.node("WhenTimerIsTriggered");
        int second = addStatus(d, self, 50, 2);
        int remove = d.node("RemoveUnitStatus");
        d.wire(self, 0, start, 0).put(start, 1, 6, "clock").put(start, 3, 10, List.of(1f));
        d.wire(self, 0, remove, 0).put(remove, 1, 20, config(50)).put(remove, 2, 14, 1541);
        d.then(created, 0, first).then(first, 0, start);
        d.then(rings, 0, second).then(second, 0, remove);
        int changed = d.node("WhenUnitStatusChanges");
        int before = d.print(changed, 7);
        d.then(changed, 0, before);
        var machine = this.level(d, true);
        machine.start(0);
        for (int now = 200; now <= 3200; now += 200) machine.tick(now);
        assertEquals(
                List.of(
                        "show 80900225",
                        "ADDED 50 1",
                        "0",
                        "CHANGED 50 3",
                        "CHANGED 50 2",
                        "1",
                        "3",
                        "ENDED 50 0"),
                this.log.lines);
    }

    @Test
    void timersRunInStepsAndStopWithTheirEntity() {
        var d = new Draft();
        int created = d.node("WhenEntityIsCreated");
        int self = d.node("GetSelfEntity");
        int start = d.node("StartTimer");
        int rings = d.node("WhenTimerIsTriggered");
        int step = d.print(rings, 3);
        int round = d.print(rings, 4);
        d.wire(self, 0, start, 0).put(start, 1, 6, "clock").put(start, 2, 4, true);
        d.put(start, 3, 10, List.of(1f, 3f)).then(created, 0, start);
        d.then(rings, 0, step).then(step, 0, round);
        var machine = this.level(d, true);
        machine.start(0);
        for (int now = 200; now <= 4200; now += 200) machine.tick(now);
        assertEquals(List.of("show 80900225", "0", "1", "1", "1", "0", "2"), this.log.lines);
        machine.close();
        machine.tick(100_000);
        assertEquals(7, this.log.lines.size());
    }

    @Test
    void variablesTellAboutChangesAndLogicInCirclesIsStopped() {
        var d = new Draft();
        int created = d.node("WhenEntityIsCreated");
        int first = d.node("SetNodeGraphVariable");
        int changed = d.node("WhenNodeGraphVariableChanges");
        int text = d.print(changed, 3);
        int sum = d.node("Addition");
        int again = d.node("SetNodeGraphVariable");
        d.put(first, 0, 6, "count").put(first, 1, 3, 6).then(created, 0, first);
        d.wire(changed, 4, sum, 0).put(sum, 1, 3, 1);
        d.put(again, 0, 6, "count").wire(sum, 0, again, 1);
        d.then(changed, 0, text).then(text, 0, again);
        var machine = this.level(d, true);
        assertTimeoutPreemptively(java.time.Duration.ofSeconds(20), () -> machine.start(0));
        assertEquals(List.of("show 80900225", "5", "6", "7"), this.log.lines.subList(0, 4));
        machine.tick(200);
    }

    @Test
    void thingsCanBeMadeAndTakenAway() {
        var d = new Draft();
        int created = d.node("WhenEntityIsCreated");
        int make = d.node("CreatePrefab");
        int gone = d.node("DestroyEntity");
        int removed = d.node("WhenEntityIsDestroyed");
        int where = d.print(removed, 2);
        int level = d.node("GetSelfEntity");
        int same = d.node("Equal");
        int branch = d.node("DoubleBranch");
        d.wire(level, 0, same, 0).wire(created, 0, same, 1).wire(same, 0, branch, 0);
        d.put(make, 0, 21, new Reference(0, 20001225)).put(make, 1, 12, new Vec(1, 2.5f, 3));
        d.wire(make, 0, gone, 0);
        d.then(created, 0, branch).then(branch, 0, make).then(make, 0, gone).then(removed, 0, where);
        this.level(d, false).start(0);
        assertEquals(
                List.of("show 80900225", "show 80900225", "hide 80900225", "(1, 2.5, 3)"),
                this.log.lines);
    }

    @Test
    void turningBackAndForthEndsWhereItBegan() {
        var angles = new Vec(20, 130, -40);
        var there = new Vec(1, 2, 3).rotated(angles);
        assertEquals(0, there.unrotated(angles).minus(new Vec(1, 2, 3)).length(), 1e-4);
        var east = new Vec(0, 0, 1).rotated(new Vec(0, 90, 0));
        assertEquals(0, east.minus(new Vec(1, 0, 0)).length(), 1e-4);
    }

    @Test
    void aGlobalTimerCountsDownAndCanBePaused() {
        var d = new Draft();
        int created = d.node("WhenEntityIsCreated");
        int self = d.node("GetSelfEntity");
        int start = d.node("StartGlobalTimer");
        int more = d.node("IncreaseGlobalTimerValue");
        int rings = d.node("WhenGlobalTimerIsTriggered");
        d.wire(self, 0, start, 0).put(start, 1, 6, "round").then(created, 0, start);
        d.wire(self, 0, more, 0).put(more, 1, 6, "round").put(more, 2, 5, 2f).then(start, 0, more);
        d.then(rings, 0, d.print(rings, 2));
        var machine = this.level(d, true);
        machine.start(1000);
        var clock =
                machine.entities().stream()
                        .flatMap(entity -> entity.getClocks().values().stream())
                        .findFirst()
                        .orElseThrow();
        this.log.lines.clear();
        machine.tick(3000);
        assertEquals(5f, clock.seconds(3000), 0.01f);
        clock.pause(3000);
        machine.tick(20000);
        assertEquals(5f, clock.seconds(20000), 0.01f);
        clock.resume(20000);
        machine.tick(24000);
        assertEquals(List.of(), this.log.lines);
        machine.tick(25100);
        assertEquals(List.of("round"), this.log.lines);
        machine.tick(40000);
        assertEquals(1, this.log.lines.size());
    }

    @Test
    void anObjectMovesAndTurns() {
        var d = new Draft();
        int created = d.node("WhenEntityIsCreated");
        int self = d.node("GetSelfEntity");
        int move = d.node("AddUniformBasicLinearMotionDevice");
        int turn = d.node("AddUniformBasicRotationBasedMotionDevice");
        int over = d.node("WhenBasicMotionDeviceStops");
        d.wire(self, 0, move, 0).put(move, 1, 6, "up").put(move, 2, 5, 2f);
        d.put(move, 3, 12, new Vec(0, 3, 0)).then(created, 0, move);
        d.wire(self, 0, turn, 0).put(turn, 1, 6, "spin").put(turn, 2, 5, 4f).put(turn, 3, 5, 30f);
        d.put(turn, 4, 12, new Vec(0, 1, 0)).then(move, 0, turn);
        d.then(over, 0, d.print(over, 2));
        var machine = this.level(d, true);
        machine.start(0);
        this.log.lines.clear();
        var sign =
                machine.entities().stream()
                        .filter(entity -> !entity.getMotions().isEmpty())
                        .findFirst()
                        .orElseThrow();
        machine.tick(1000);
        assertEquals(3f, sign.getPosition().y(), 0.01f);
        assertEquals(30f, sign.getRotation().y(), 0.01f);
        machine.tick(2500);
        assertEquals(6f, sign.getPosition().y(), 0.01f);
        assertEquals(75f, sign.getRotation().y(), 0.01f);
        assertEquals(List.of("up"), this.log.lines);
        machine.tick(9000);
        assertEquals(120f, sign.getRotation().y(), 0.01f);
        assertEquals(List.of("up", "spin"), this.log.lines);
    }

    @Test
    void anObjectFollowsItsPathThereAndBack() {
        var d = new Draft();
        d.device = device(true);
        d.then(d.node("WhenPathReachesWaypoint"), 0, d.print(1, 4));
        var machine = this.level(d, true);
        machine.start(0);
        this.log.lines.clear();
        var sign = moving(machine);
        machine.tick(1000);
        assertEquals(new Vec(10, 2, 0), sign.getPosition());
        assertEquals(List.of(), this.log.lines);
        machine.tick(3000);
        assertEquals(new Vec(12, 4, 0), sign.getPosition());
        machine.tick(4500);
        assertEquals(new Vec(13, 4, 0), sign.getPosition());
        machine.tick(7000);
        assertEquals(new Vec(10, 2, 0), sign.getPosition());
        assertEquals(List.of("1", "2", "1"), this.log.lines);
        machine.tick(9000);
        assertEquals(new Vec(10, 2, 0), sign.getPosition());

        // The game counts from the start of the path
        var move = sign.describeMotions(20_000);
        assertEquals(11_000, move.getMoverList(0).getStartTime());
        assertEquals(0f, move.getStartPosition().getY(), 0.01f);
    }

    /** The game adds the second place and rotation to the first, so only one of them may be set. */
    @Test
    void aMovingObjectIsNotSentTwiceAsFarAway() {
        var entity = new GraphEntity(5, GraphEntity.OBJECT, new Reference(0, 1), 1);
        entity.setPosition(new Vec(3, 40, 13));
        entity.setRotation(new Vec(0, 30, 0));
        var move = entity.describeMotions(0);
        assertEquals(40f, move.getStartPosition().getY());
        assertEquals(0f, move.getVector6().getY());
        assertNotEquals(move.getRotation7(), move.getRotation8());
        assertEquals(GraphTurn.of(Vec.ZERO).describe(), move.getRotation8());
    }

    @Test
    void aNodeStartsWhatIsSetUpAtTheObject() {
        var d = new Draft();
        d.device = device(false);
        int created = d.node("WhenEntityIsCreated");
        int self = d.node("GetSelfEntity");
        int start = d.node("ActivateBasicMotionDevice");
        int count = d.node("GetTheNumberOfWaypointsInTheGlobalPath");
        d.wire(self, 0, start, 0).put(start, 1, 6, "lift").put(count, 0, 3, 1);
        d.then(created, 0, start).then(start, 0, d.print(count, 0));
        var machine = this.level(d, true);
        machine.start(0);
        assertTrue(this.log.lines.contains("3"));
        assertEquals("lift", moving(machine).getMotions().get("lift").getName());
    }

    @Test
    void aNameplateIsShownAndHidden() {
        var d = new Draft();
        d.nameplate = true;
        int created = d.node("WhenEntityIsCreated");
        int self = d.node("GetSelfEntity");
        int hide = d.node("DeleteEntityActiveNameplate");
        d.wire(self, 0, hide, 0).put(hide, 1, 20, new GraphValues.Reference(1, 77));
        var machine = this.level(d, true);
        machine.start(0);
        var plate =
                machine.entities().stream()
                        .filter(entity -> !entity.labels(GraphEntity.NAMEPLATE).isEmpty())
                        .findFirst()
                        .orElseThrow();
        var shown = plate.describe(1, 0, 0).getComponentListList();
        assertTrue(shown.stream().anyMatch(part -> part.getNameplates().getIndexListList().equals(List.of(1))));
        d.then(created, 0, hide);
        machine = this.level(d, true);
        machine.start(0);
        for (var entity : machine.entities())
            assertEquals(List.of(), entity.shownLabels(GraphEntity.NAMEPLATE));
    }

    @Test
    void aTimerOfAnObjectStartsWithIt() {
        var d = new Draft();
        d.clock = "round";
        int rings = d.node("WhenGlobalTimerIsTriggered");
        d.then(rings, 0, d.print(rings, 2));
        var machine = this.level(d, true);
        machine.start(0);
        this.log.lines.clear();
        machine.tick(4900);
        assertEquals(List.of(), this.log.lines);
        machine.tick(5000);
        assertEquals(List.of("round"), this.log.lines);
    }

    @Test
    void aGroupComesAndGoes() {
        var d = new Draft();
        d.waits = true;
        int timer = d.node("WhenEntityIsCreated");
        int is = d.node("QueryGUIDByEntity");
        int same = d.node("Equal");
        int branch = d.node("DoubleBranch");
        int on = d.node("ActivateDisableEntityDeploymentGroup");
        int off = d.node("ActivateDisableEntityDeploymentGroup");
        d.wire(timer, 0, is, 0).wire(is, 0, same, 0).put(same, 1, 2, GraphMachine.LEVEL_GUID);
        d.wire(same, 0, branch, 0).then(timer, 0, branch).then(branch, 0, on).then(branch, 1, off);
        d.put(on, 0, 3, 2).put(on, 1, 4, true).put(off, 0, 3, 2).put(off, 1, 4, false);
        this.level(d, false).start(0);
        assertEquals(List.of("show 80900225", "hide 80900225"), this.log.lines);
    }

    @Test
    void aPlayerBeginsAtItsPointAndComesBackAtTheLastOne() {
        var d = new Draft();
        int point = d.node("ActivateRevivePoint");
        int created = d.node("WhenEntityIsCreated");
        int all = d.node("GetListOfPlayerEntitiesOnTheField");
        int first = d.node("GetCorrespondingValueFromList");
        int hurt = d.node("LoseHP");
        int figure = d.node("GetActiveCharacterOfSpecifiedPlayer");
        d.wire(all, 0, first, 0).put(first, 1, 3, 0).wire(first, 0, figure, 0);
        d.wire(figure, 0, hurt, 0).put(hurt, 1, 5, 500f).put(hurt, 2, 4, false).then(created, 0, hurt);
        d.wire(first, 0, point, 0).put(point, 1, 3, 4).then(hurt, 0, point);
        var machine = this.level(d, false);
        machine.start(0);
        assertEquals(2, machine.placeOf(1).getPosition().getY());
        machine.join(1, Vec.ZERO);
        assertEquals(List.of("show 80900225", "health 1.0"), this.log.lines);
        assertEquals(4, machine.placeOf(1).getId());
    }

    @Test
    void whatIsCarriedIsCounted() {
        var d = new Draft();
        int created = d.node("WhenEntityIsCreated");
        int self = d.node("GetSelfEntity");
        int add = d.node("IncreaseInventoryItemQuantity");
        int take = d.node("IncreaseInventoryItemQuantity");
        int changes = d.node("WhenTheQuantityOfInventoryItemChanges");
        int gone = d.node("WhenItemIsLostFromInventory");
        var coin = new Reference(1, 7);
        d.wire(self, 0, add, 0).put(add, 1, 20, coin).put(add, 2, 3, 3);
        d.wire(self, 0, take, 0).put(take, 1, 20, coin).put(take, 2, 3, -5);
        d.then(created, 0, add).then(add, 0, take);
        d.then(changes, 0, d.print(changes, 4)).then(gone, 0, d.print(gone, 3));
        this.level(d, true).start(0);
        assertEquals(List.of("show 80900225", "3", "3", "0"), this.log.lines);
    }

    @Test
    void aSignalReachesWhoWaitsForIt() {
        var d = new Draft();
        int created = d.node("WhenEntityIsCreated");
        int send = d.ownNode(SEND);
        int wait = d.ownNode(WAIT);
        d.put(send, 0, 3, 42).then(created, 0, send);
        int second = d.print(wait, 4);
        d.then(wait, 0, d.print(wait, 3), second);
        this.level(d, true).start(0);
        assertEquals(List.of("show 80900225", "42", "0"), this.log.lines);
    }
}
