package emu.grasscutter.game.beyond.graph;

import static emu.grasscutter.game.beyond.graph.GraphNodes.*;

import emu.grasscutter.game.beyond.graph.GraphValues.*;
import emu.grasscutter.net.proto.BeyondGraph._GraphToPointKind;
import java.util.*;
import java.util.function.*;

/** The nodes that ask or change something in the level. */
final class GraphEntityNodes {
    private GraphEntityNodes() {}

    /** Like {@link GraphNodes#act}, but nothing happens when the entity is gone. */
    static void on(String name, BiConsumer<GraphCall, GraphEntity> action) {
        act(
                name,
                c -> {
                    var entity = c.entity(0);
                    if (entity != null) action.accept(c, entity);
                });
    }

    static void of(String name, BiFunction<GraphCall, GraphEntity, Object> value) {
        value(
                name,
                c -> {
                    var entity = c.entity(0);
                    return entity == null ? null : value.apply(c, entity);
                });
    }

    static List<Object> all(GraphCall c, Predicate<GraphEntity> wanted) {
        return new ArrayList<>(c.machine.alive().stream().filter(wanted).toList());
    }

    private static List<Object> some(List<Object> entities, Predicate<GraphEntity> wanted) {
        var result = new ArrayList<Object>();
        for (var entity : entities)
            if (entity instanceof GraphEntity known && wanted.test(known)) result.add(known);
        return result;
    }

    static void register() {
        values();
        entities();
        questions();
        players();
        timers();
        motions();
        results();
        GraphLifeNodes.register();
        GraphBagNodes.register();
        GraphStageNodes.register();
        GraphEffectNodes.register();
        GraphStatusNodes.register();
    }

    private static void values() {
        on(
                "SetCustomVariable",
                (c, entity) ->
                        c.machine.setVariable(entity, c.text(1), c.in(2), unlessForbidden(c, 4)));
        of("GetCustomVariable", (c, entity) -> variable(entity, c.text(1)));
        of("QueryCustomVariableSnapshot", (c, entity) -> variable(entity, c.text(1)));
        on(
                "SetPresetStatus",
                (c, entity) -> {
                    var before = entity.getStates().put(c.integer(1), c.integer(2));
                    if (before != null && before == c.integer(2)) return;
                    c.machine.host.changed(entity);
                    c.machine.raise(
                            entity,
                            "WhenPresetStatusChanges",
                            entity,
                            entity.getGuid(),
                            c.integer(1),
                            before == null ? 0 : before,
                            c.integer(2));
                });
        of("GetPresetStatus", (c, entity) -> entity.getStates().get(c.integer(1)));
        on("AddUnitTagToEntity", (c, entity) -> entity.getTags().add(c.integer(1)));
        on("RemoveUnitTagFromEntity", (c, entity) -> entity.getTags().remove(c.integer(1)));
        on("ClearUnitTagsFromEntity", (c, entity) -> entity.getTags().clear());
        of("GetEntityUnitTagList", (c, entity) -> new ArrayList<Object>(entity.getTags()));
        of("QueryEntityFaction", (c, entity) -> entity.getFaction());
        on(
                "SetEntityFaction",
                (c, entity) -> {
                    int before = entity.getFaction();
                    if (before == c.integer(1)) return;
                    entity.setFaction(c.integer(1));
                    c.machine.raise(
                            entity,
                            "WhenEntityFactionChanges",
                            entity,
                            entity.getGuid(),
                            before,
                            entity.getFaction());
                });
    }

    private static Object variable(GraphEntity entity, String name) {
        var variable = entity.getVariables().get(name);
        return variable == null ? null : variable.getValue();
    }

    private static void entities() {
        act("CreateEntity", c -> c.machine.createKnown(c.integer(0), c.list(1)));
        for (var name : List.of("CreatePrefab", "CreateProjectile"))
            act(
                    name,
                    c ->
                            c.set(
                                    0,
                                    c.machine.create(
                                            c.ref(0), c.vec(1), c.vec(2), c.entity(3), c.list(6))));
        on("DestroyEntity", (c, entity) -> c.machine.disappear(entity, true));
        on("RemoveEntity", (c, entity) -> c.machine.disappear(entity, false));
        on(
                "ActivateDisableTab",
                (c, entity) -> part(c, entity, GraphEntity.OPTION, c.integer(1), c.bool(2)));
        on(
                "ActivateDisableCollisionTrigger",
                (c, entity) -> part(c, entity, GraphEntity.TRIGGER, c.integer(1), c.bool(2)));
        on("ActivateDisableCollisionTriggerSource", GraphEntityNodes::component);
        on("ActivateDisableFollowMotionDevice", GraphEntityNodes::component);
        on(
                "ActivateDisableModelDisplay",
                (c, entity) -> {
                    entity.setVisible(c.bool(1));
                    c.machine.host.visibilityChanged(entity);
                });
        on(
                "ActivateDisableNativeCollision",
                (c, entity) -> {
                    entity.setSolid(c.bool(1));
                    c.machine.host.collisionChanged(entity);
                });
        on(
                "ActivateDisableNativeCollisionClimbability",
                (c, entity) -> {
                    entity.setClimbable(c.bool(1));
                    c.machine.host.collisionChanged(entity);
                });
    }

    static void component(GraphCall c, GraphEntity entity) {
        int component = c.integer(1);
        entity.getActiveComponents().put(component, c.bool(2));
        c.machine.host.componentSwitched(entity, component, c.bool(2));
    }

    static void part(
            GraphCall c, GraphEntity entity, int component, int index, boolean active) {
        if (entity.isPartActive(component, index) == active) return;
        entity.setPartActive(component, index, active);
        c.machine.host.switched(entity, component, index, active);
    }

    private static void questions() {
        value("GetSelfEntity", GraphCall::self);
        value("QueryEntityByGUID", c -> c.machine.byGuid(c.integer(0)));
        of("QueryGUIDByEntity", (c, entity) -> entity.getGuid());
        of("GetEntityType", (c, entity) -> entity.getType());
        of("QueryIfEntityIsOnTheField", (c, entity) -> entity.isOnField());
        data(
                "GetEntityLocationAndRotation",
                c -> {
                    var entity = c.entity(0);
                    if (entity == null) return;
                    c.set(0, entity.getPosition());
                    c.set(1, entity.getRotation());
                });
        value(
                "GetTheNumberOfWaypointsInTheGlobalPath",
                c -> {
                    var path = c.machine.getPaths().get(c.integer(0));
                    return path == null ? 0 : path.size();
                });
        data(
                "GetSpecifiedWaypointInfo",
                c -> {
                    var path = c.machine.getPaths().get(c.integer(0));
                    var point = path == null ? null : path.point(c.integer(1));
                    if (point == null) return;
                    c.set(0, GraphValues.vector(point.getPosition()));
                    c.set(1, GraphValues.vector(point.getRotation()));
                });
        of(
                "GetEntityForwardVector",
                (c, entity) -> new Vec(0, 0, 1).rotated(entity.getRotation()));
        of("GetEntityRightVector", (c, entity) -> new Vec(1, 0, 0).rotated(entity.getRotation()));
        of("GetEntityUpwardVector", (c, entity) -> new Vec(0, 1, 0).rotated(entity.getRotation()));
        of("GetOwnerEntity", (c, entity) -> entity.getOwner());
        of(
                "GetListOfEntitiesOwnedByTheEntity",
                (c, entity) -> all(c, other -> other.getOwner() == entity));

        value("GetAllEntitiesOnTheField", c -> all(c, entity -> true));
        value(
                "GetSpecifiedTypeOfEntityOnTheField",
                c -> all(c, entity -> entity.getType() == c.integer(0)));
        value(
                "GetEntityWithSpecifiedPrefabIDOnTheField",
                c -> all(c, entity -> entity.getTemplate().equals(c.ref(0))));
        value("GetEntityListByUnitTag", c -> all(c, entity -> entity.getTags().contains(c.integer(0))));
        value(
                "GetEntityListBySpecifiedType",
                c -> some(c.list(0), entity -> entity.getType() == c.integer(1)));
        value(
                "GetEntityListBySpecifiedPrefabID",
                c -> some(c.list(0), entity -> entity.getTemplate().equals(c.ref(1))));
        value(
                "GetEntityListBySpecifiedFaction",
                c -> some(c.list(0), entity -> entity.getFaction() == c.integer(1)));
        value(
                "GetEntityListBySpecifiedRange",
                c ->
                        some(
                                c.list(0),
                                entity ->
                                        entity.getPosition().minus(c.vec(1)).length()
                                                <= c.decimal(2)));
        of(
                "GetAllEntitiesWithinTheCollisionTrigger",
                (c, entity) ->
                        new ArrayList<Object>(
                                entity.inside.getOrDefault(c.integer(1), Set.of())));
        data(
                "QueryPresetPointPositionRotation",
                c -> {
                    var point = c.machine.point(c.integer(0));
                    if (point == null) return;
                    c.set(0, GraphValues.vector(point.getPosition()));
                    c.set(1, GraphValues.vector(point.getRotation()));
                });
        value(
                "GetPresetPointListByUnitTag",
                c -> {
                    var found = new ArrayList<Object>();
                    for (var point : c.machine.points())
                        if (point.getTagListList().contains(c.integer(0))) found.add(point.getId());
                    return found;
                });
        value("QueryGameTimeElapsed", c -> c.machine.elapsedSeconds());
    }

    private static void players() {
        value(
                "GetListOfPlayerEntitiesOnTheField",
                c -> all(c, entity -> entity.getType() == GraphEntity.PLAYER));
        of(
                "GetAllCharacterEntitiesOfSpecifiedPlayer",
                (c, player) -> {
                    var character = c.machine.character(player);
                    return character == null
                            ? new ArrayList<>()
                            : new ArrayList<Object>(List.of(character));
                });
        of("GetActiveCharacterOfSpecifiedPlayer", (c, player) -> c.machine.character(player));
        of(
                "GetPlayerEntityToWhichTheCharacterBelongs",
                (c, entity) ->
                        entity.getType() == GraphEntity.PLAYER ? entity : entity.getOwner());
        of("GetPlayerNickname", (c, player) -> c.machine.host.nickname(player));
        value("GetPlayerGUIDByPlayerID", c -> GraphMachine.FIRST_PLAYER_GUID + c.integer(0) - 1);
        value("GetPlayerIDByPlayerGUID", c -> c.integer(0) - GraphMachine.FIRST_PLAYER_GUID + 1);
        value(
                "QueryGameModeAndPlayerNumber",
                c -> all(c, entity -> entity.getType() == GraphEntity.PLAYER).size());
        for (var name : List.of("TeleportPlayerBeyondMode", "TeleportPlayerClassicMode"))
            on(name, (c, player) -> c.machine.host.teleport(player, c.vec(1), c.vec(2)));
        on(
                "SwitchCurrentInterfaceLayout",
                (c, player) -> {
                    c.machine.showLayout(player, c.integer(1));
                    c.machine.host.layoutChanged(player);
                });
        of("GetPlayerSCurrentUILayout", (c, player) -> player.getLayout());
        on("SetUIControlGroupStatus", (c, player) -> control(c, player, c.integer(2)));
        on("ActivateUIControlGroupInControlGroupLibrary", (c, player) -> control(c, player, 1901));
        on("RemoveUIControlGroupFromControlGroupLibrary", (c, player) -> control(c, player, 1900));
    }

    private static void control(GraphCall c, GraphEntity player, int status) {
        player.getControls().put(c.integer(1), status);
        c.machine.host.controlChanged(player, c.integer(1), status);
    }

    private static void motions() {
        on(
                "AddUniformBasicLinearMotionDevice",
                (c, entity) ->
                        c.machine.startMotion(
                                GraphMotion.linear(
                                        entity, c.text(1), c.decimal(2), c.vec(3), c.machine.now())));
        on(
                "AddUniformBasicRotationBasedMotionDevice",
                (c, entity) ->
                        c.machine.startMotion(
                                GraphMotion.rotation(
                                        entity,
                                        c.text(1),
                                        c.decimal(2),
                                        c.decimal(3),
                                        c.vec(4),
                                        c.machine.now())));
        on(
                "AddBasicTargetOrientedRotationBasedMotionDevice",
                (c, entity) ->
                        c.machine.startMotion(
                                GraphMotion.toRotation(
                                        entity, c.text(1), c.decimal(2), c.vec(3), c.machine.now())));
        on(
                "ActivateFixedPointMotionDevice",
                (c, entity) ->
                        c.machine.startMotion(
                                c.machine.toPoint(
                                        entity,
                                        c.text(1),
                                        _GraphToPointKind.newBuilder()
                                                .setWay(c.integer(2))
                                                .setSpeed(c.decimal(3))
                                                .setPosition(GraphValues.vector(c.vec(4)))
                                                .setRotation(GraphValues.vector(c.vec(5)))
                                                .setKeepsRotation(c.bool(6))
                                                .setGiven(c.integer(7))
                                                .setSeconds(c.decimal(8))
                                                .build())));
        on(
                "ActivateBasicMotionDevice",
                (c, entity) -> {
                    for (var device : entity.motionDevices())
                        if (device.getName().equals(c.text(1)))
                            c.machine.startMotions(entity, device);
                });
        on(
                "StopAndDeleteBasicMotionDevice",
                (c, entity) -> {
                    for (var motion : List.copyOf(entity.getMotions().values()))
                        if (c.bool(2) || motion.getName().equals(c.text(1)))
                            c.machine.stopMotion(motion);
                });
        motion("PauseBasicMotionDevice", (c, motion) -> motion.pause(c.machine.now()));
        motion("RecoverBasicMotionDevice", (c, motion) -> motion.resume(c.machine.now()));
    }

    private static void motion(String name, BiConsumer<GraphCall, GraphMotion> change) {
        on(
                name,
                (c, entity) -> {
                    var motion = entity.getMotions().get(c.text(1));
                    if (motion == null) return;
                    change.accept(c, motion);
                    c.machine.host.motionChanged(motion);
                });
    }

    private static void timers() {
        on(
                "StartTimer",
                (c, entity) ->
                        c.machine.startTimer(
                                entity, c.text(1), c.bool(2), c.list(3), c.integer(4)));
        on("PauseTimer", (c, entity) -> c.machine.pauseTimer(entity, c.text(1), true));
        on("ResumeTimer", (c, entity) -> c.machine.pauseTimer(entity, c.text(1), false));
        on("StopTimer", (c, entity) -> c.machine.stopTimer(entity, c.text(1)));

        on("StartGlobalTimer", (c, entity) -> c.machine.startClock(entity, c.text(1)));
        clock("PauseGlobalTimer", (c, clock) -> clock.pause(c.machine.now()));
        clock("RecoverGlobalTimer", (c, clock) -> clock.resume(c.machine.now()));
        clock("StopGlobalTimer", (c, clock) -> clock.stop(c.machine.now()));
        clock("IncreaseGlobalTimerValue", (c, clock) -> clock.add(c.decimal(2), c.machine.now()));
        of(
                "GetCurrentGlobalTimerTime",
                (c, entity) -> {
                    var clock = entity.getClocks().get(c.text(1));
                    return clock == null ? 0f : clock.seconds(c.machine.now());
                });
    }

    private static void clock(String name, BiConsumer<GraphCall, GraphClock> change) {
        on(
                name,
                (c, entity) -> {
                    var clock = entity.getClocks().get(c.text(1));
                    if (clock == null || clock.getStatus() == GraphClock.STOPPED) return;
                    change.accept(c, clock);
                    c.machine.host.clockChanged(clock);
                });
    }

    /** What stands at the end of a game. The numbers are only kept until then. */
    private static void results() {
        act("SettleStage", c -> c.machine.settle());
        counter("PlayerSettlementRankingValue");
        counter("PlayerSettlementSuccessStatus");
        on("SetPlayerEscapeValidity", (c, player) -> player.getCounters().put("escape", c.bool(1) ? 1 : 0));
        of("GetPlayerEscapeValidity", (c, player) -> player.getCounters().getOrDefault("escape", 1) == 1);
        on(
                "SetPlayerSettlementScoreboardDataDisplay",
                (c, player) -> player.getScores().put(c.integer(1), java.util.Map.entry(c.text(2), c.text(3))));

        on("NoOfTasksConfigured", (c, player) -> player.getCounters().put("task" + c.integer(1), c.integer(2)));
        on(
                "IncreaseTaskCount",
                (c, player) ->
                        player.getCounters().merge("task" + c.integer(1), c.integer(2), Integer::sum));
        of("QuerySpecifiedTaskCount", (c, player) -> count(player, "task" + c.integer(1)));
        on(
                "SetAchievementProgressTally",
                (c, player) -> player.getCounters().put("achievement" + c.integer(1), c.integer(2)));
        on(
                "IncreaseAchievementProgressTally",
                (c, player) ->
                        player.getCounters()
                                .merge("achievement" + c.integer(1), c.integer(2), Integer::sum));
    }

    private static void counter(String name) {
        on("Set" + name, (c, player) -> player.getCounters().put(name, c.integer(1)));
        of("Get" + name, (c, player) -> count(player, name));
    }

    static int count(GraphEntity player, String name) {
        return player.getCounters().getOrDefault(name, 0);
    }
}
