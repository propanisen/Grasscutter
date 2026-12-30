package emu.grasscutter.game.beyond.graph;

import static emu.grasscutter.game.beyond.graph.GraphEntityNodes.*;
import static emu.grasscutter.game.beyond.graph.GraphNodes.*;

import emu.grasscutter.game.beyond.graph.GraphValues.Reference;
import emu.grasscutter.net.proto.BeyondGraph._GraphLookInfo;
import java.util.*;

/** Factions, classes, ranks, the time of day and the switches for single parts of objects. */
final class GraphStageNodes {
    private static final int COLLISION = 8,
            NAMEPLATE = GraphEntity.NAMEPLATE,
            BUBBLE = GraphEntity.BUBBLE,
            LIGHTS = 38, OBSTACLES = 41;

    private GraphStageNodes() {}

    static void register() {
        for (var name : List.of("FactionSettlementRankingValue", "FactionSettlementSuccessStatus")) {
            act("Set" + name, c -> c.machine.getFactionCounters().put(name + c.integer(0), c.integer(1)));
            value("Get" + name, c -> c.machine.getFactionCounters().getOrDefault(name + c.integer(0), 0));
        }
        // How factions see each other can be set in the editor; without that all others are enemies.
        value("QueryIfFactionIsHostile", c -> c.integer(0) != c.integer(1));

        act("SendSignal", c -> c.machine.send(c));
        ranks();
        classes();
        time();
        groups();
        parts();
        looks();
    }

    private static void ranks() {
        on("SetPlayerRankScoreChange", (c, player) -> player.getCounters().put("rank" + c.integer(1), c.integer(2)));
        of("GetPlayerRankScoreChange", (c, player) -> count(player, "rank" + c.integer(1)));
        data(
                "GetPlayerRankInfo",
                c -> {
                    for (int i = 0; i < 4; i++) c.set(i, 0);
                });
        on(
                "SwitchTheScoringGroupThatAffectsPlayerSCompetitiveRank",
                (c, player) -> player.getCounters().put("score group", c.integer(1)));
        for (var name :
                List.of(
                        "UpdatePlayerLeaderboardScore",
                        "SetPlayerLeaderboardScoreAsInteger",
                        "SetPlayerLeaderboardScoreAsFloat"))
            act(
                    name,
                    c -> {
                        for (var id : c.list(0)) {
                            var player =
                                    c.machine.byGuid(
                                            GraphMachine.FIRST_PLAYER_GUID + GraphValues.integer(id) - 1);
                            if (player != null)
                                player.getCounters().put("leaderboard" + c.integer(2), Math.round(c.decimal(1)));
                        }
                    });
        of(
                "QueryIfAchievementIsCompleted",
                (c, player) -> count(player, "achievement" + c.integer(1)) > 0);
    }

    private static void classes() {
        of("QueryPlayerClass", (c, player) -> player.getPlayerClass());
        of(
                "QueryPlayerClassLevel",
                (c, player) -> player.getCounters().getOrDefault("class level " + c.ref(1), 1));
        on(
                "ChangePlayerClass",
                (c, player) -> {
                    var before = player.getPlayerClass();
                    var now = c.ref(1);
                    if (now == null || now.equals(before)) return;
                    player.setPlayerClass(now);
                    c.machine.raise(
                            player, "WhenPlayerClassIsRemoved", player, player.getGuid(), before, now);
                    c.machine.raise(
                            player, "WhenPlayerClassChanges", player, player.getGuid(), before, now);
                });
        on(
                "ChangePlayerSCurrentClassLevel",
                (c, player) -> {
                    var key = "class level " + player.getPlayerClass();
                    int before = player.getCounters().getOrDefault(key, 1);
                    if (before == c.integer(1)) return;
                    player.getCounters().put(key, c.integer(1));
                    c.machine.raise(
                            player,
                            "WhenPlayerClassLevelChanges",
                            player,
                            player.getGuid(),
                            before,
                            c.integer(1));
                });
    }

    private static void time() {
        data(
                "QueryCurrentEnvironmentTime",
                c -> {
                    c.set(0, c.machine.hours());
                    c.set(1, c.machine.day());
                });
        act("SetCurrentEnvironmentTime", c -> c.machine.setTime(c.decimal(0), c.machine.timeSpeed()));
        act("SetEnvironmentTimePassageSpeed", c -> c.machine.setTime(c.machine.hours(), c.decimal(0)));
    }

    private static void groups() {
        act("ActivateDisableEntityDeploymentGroup", c -> c.machine.activateGroup(c.integer(0), c.bool(1)));
        value(
                "GetCurrentlyActiveEntityDeploymentGroupList",
                c -> new ArrayList<Object>(c.machine.getActiveGroups()));
    }

    private static void looks() {
        on(
                "EditModelColorMaterial",
                (c, entity) -> {
                    var look =
                            entity.getLook() == null
                                    ? _GraphLookInfo.newBuilder()
                                    : entity.getLook().toBuilder();
                    if (c.bool(1))
                        look.setIsColored(c.bool(2))
                                .setColor(c.integer(3))
                                .setOpacity(c.decimal(4))
                                .setBlend(c.integer(5));
                    if (c.bool(6)) look.setHasMaterial(c.bool(7)).setMaterial(c.integer(8));
                    entity.setLook(look.build());
                    c.machine.host.lookChanged(entity);
                });
        data(
                "GetModelColorMaterial",
                c -> {
                    var entity = c.entity(0);
                    if (entity == null || entity.getLook() == null) return;
                    var look = entity.getLook();
                    c.set(0, look.getIsColored());
                    c.set(1, look.getBlend());
                    c.set(2, look.getColor());
                    c.set(3, look.getOpacity());
                    c.set(4, look.getHasMaterial());
                    c.set(5, look.getMaterial());
                });
        on("AddEntityActiveNameplate", (c, e) -> label(c, e, NAMEPLATE, List.of(c.ref(1)), true, false));
        on("DeleteEntityActiveNameplate", (c, e) -> label(c, e, NAMEPLATE, List.of(c.ref(1)), false, false));
        on("SetEntityActiveNameplate", (c, e) -> label(c, e, NAMEPLATE, c.list(1), true, true));
        on("SwitchActiveTextBubble", (c, e) -> label(c, e, BUBBLE, List.of(c.ref(1)), true, true));
    }

    /** Shows or hides some nameplates or text bubbles, with "only" all others go away. */
    private static void label(
            GraphCall c, GraphEntity entity, int component, List<?> kinds, boolean shown, boolean only) {
        for (var label : entity.labels(component)) {
            var kind = new Reference(label.getKind().getCategory(), label.getKind().getId());
            if (kinds.contains(kind)) entity.setPartActive(component, label.getIndex(), shown);
            else if (only) entity.setPartActive(component, label.getIndex(), false);
        }
        c.machine.host.labelsChanged(entity, component);
    }

    private static void parts() {
        on("ActivateDisableExtraCollision", (c, e) -> part(c, e, COLLISION, c.integer(1), c.bool(2)));
        on("ToggleEntityLightSource", (c, e) -> part(c, e, LIGHTS, c.integer(1), c.bool(2)));
        act(
                "EnableDisablePathfindingObstacle",
                c -> {
                    if (c.entity(1) != null)
                        part(c, c.entity(1), OBSTACLES, c.integer(2), c.bool(3));
                });
        on("EnableDisablePathfindingObstacleFeature", GraphEntityNodes::component);
        on("Activate_DisableCharacterDisruptorDevice", GraphEntityNodes::component);
    }
}
