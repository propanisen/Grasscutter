package emu.grasscutter.game.beyond.graph;

import static emu.grasscutter.game.beyond.graph.GraphEntityNodes.*;
import static emu.grasscutter.game.beyond.graph.GraphNodes.*;

import java.util.*;

/** Health, being down and coming back. */
final class GraphLifeNodes {
    private static final int LEVEL = 0, HEALTH = 1, HIGHEST_HEALTH = 2, ATTACK = 3, DEFENCE = 5;

    private GraphLifeNodes() {}

    static void register() {
        for (var name : List.of("GetCharacterAttribute", "GetObjectAttribute"))
            data(name, GraphLifeNodes::attributes);
        data(
                "GetCreationAttribute",
                c -> {
                    var entity = c.entity(0);
                    if (entity == null) return;
                    var attributes = c.machine.host.attributes(entity);
                    c.set(0, (int) attributes[LEVEL]);
                    c.set(1, attributes[HEALTH]);
                    c.set(2, attributes[HIGHEST_HEALTH]);
                    c.set(3, attributes[ATTACK + 1]);
                    c.set(4, attributes[ATTACK]);
                    for (int i = 5; i <= 8; i++) c.set(i, 0f);
                });
        on(
                "LoseHP",
                (c, entity) -> {
                    var attributes = c.machine.host.attributes(entity);
                    if (attributes[HEALTH] <= 0) return;
                    // Without "lethal" one point is always left.
                    float left =
                            Math.max(
                                    c.bool(2) ? 0 : Math.min(1, attributes[HEALTH]),
                                    attributes[HEALTH] - c.decimal(1));
                    if (left < attributes[HEALTH]) c.machine.host.healthChanged(entity, left);
                });
        on("RecoverHP", (c, entity) -> recover(c, entity, c.entity(4), c.decimal(1), new ArrayList<>()));
        act("RecoverHPDirectly", c -> recover(c, c.entity(1), c.entity(0), c.decimal(2), c.list(6)));

        on("ReviveCharacter", GraphLifeNodes::revive);
        on("Revivetheactivecharacter", (c, player) -> revive(c, c.machine.character(player)));
        on(
                "ReviveAllPlayerSCharacters",
                (c, player) -> {
                    if (!isDown(c, player)) return;
                    if (c.bool(1) && player.getCounters().containsKey("revives"))
                        player.getCounters().merge("revives", -1, (a, b) -> Math.max(0, a + b));
                    revive(c, c.machine.character(player));
                });
        on(
                "DefeatAllPlayerSCharacters",
                (c, player) -> {
                    var character = c.machine.character(player);
                    if (character != null) c.machine.host.healthChanged(character, 0);
                });
        of("QueryIfAllPlayerCharactersAreDown", GraphLifeNodes::isDown);
        on(
                "ActivateRevivePoint",
                (c, player) -> {
                    player.getRevivePoints().remove(c.integer(1));
                    player.getRevivePoints().push(c.integer(1));
                });
        on("DeactivateRevivePoint", (c, player) -> player.getRevivePoints().remove(c.integer(1)));
        on("AllowForbidPlayerToRevive", (c, player) -> player.getCounters().put("may revive", c.bool(1) ? 1 : 0));
        on("SetPlayerRemainingRevives", (c, player) -> player.getCounters().put("revives", c.integer(1)));
        of("GetPlayerRemainingRevives", (c, player) -> count(player, "revives"));
        on("SetPlayerReviveTime", (c, player) -> player.getCounters().put("revive time", c.integer(1)));
        of("GetPlayerReviveTime", (c, player) -> count(player, "revive time"));
    }

    private static void attributes(GraphCall c) {
        var entity = c.entity(0);
        if (entity == null) return;
        var attributes = c.machine.host.attributes(entity);
        c.set(0, (int) attributes[LEVEL]);
        for (int i = HEALTH; i <= DEFENCE + 1; i++) c.set(i, attributes[i]);
        for (int i = ATTACK + 4; i <= ATTACK + 5; i++) c.set(i, 0f);
    }

    private static boolean isDown(GraphCall c, GraphEntity player) {
        var character = c.machine.character(player);
        return character != null && c.machine.host.attributes(character)[HEALTH] <= 0;
    }

    private static void revive(GraphCall c, GraphEntity character) {
        if (character == null) return;
        var attributes = c.machine.host.attributes(character);
        if (attributes[HEALTH] <= 0)
            c.machine.host.healthChanged(character, attributes[HIGHEST_HEALTH]);
    }

    private static void recover(
            GraphCall c, GraphEntity entity, GraphEntity healer, float amount, List<Object> tags) {
        if (entity == null || amount <= 0) return;
        var attributes = c.machine.host.attributes(entity);
        if (attributes[HEALTH] <= 0) return;
        c.machine.host.healthChanged(
                entity, Math.min(attributes[HIGHEST_HEALTH], attributes[HEALTH] + amount));
        c.machine.raise(entity, "WhenHPIsRecovered", entity, entity.getGuid(), healer, amount, tags);
        if (healer != null)
            c.machine.raise(
                    healer,
                    "WhenInitiatingHPRecovery",
                    healer,
                    healer.getGuid(),
                    entity,
                    amount,
                    tags);
    }
}
