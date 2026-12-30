package emu.grasscutter.game.beyond;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.binout.ScenePointEntry;
import emu.grasscutter.data.excels.scene.BeyondHallData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.player.Player.SceneLoadState;
import emu.grasscutter.game.props.EnterReason;
import emu.grasscutter.game.props.SceneType;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.game.world.Scene;
import emu.grasscutter.game.world.data.TeleportProperties;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.proto.BeyondHallAuthMode._BeyondHallAuthMode;
import emu.grasscutter.net.proto.EnterTypeOuterClass.EnterType;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.scripts.ScriptLoader;
import emu.grasscutter.server.event.player.PlayerTeleportEvent.TeleportType;
import emu.grasscutter.server.packet.send.PacketBeyondHallChangeNotify;
import emu.grasscutter.server.packet.send.PacketBeyondHallDataNotify;
import emu.grasscutter.server.packet.send.PacketBeyondHallDescriptionStateNotify;
import emu.grasscutter.server.packet.send.PacketBeyondHallInviteNotify;
import emu.grasscutter.server.packet.send.PacketBeyondHallSceneInfoNotify;
import emu.grasscutter.server.packet.send.PacketBeyondHallUnlockNotify;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Consumer;

/** The public hall and the players' own ones. There is no cross-server matchmaking service. */
public final class BeyondHallSystem {
    private BeyondHallSystem() {}

    public static Retcode enterPublicHall(Player player) {
        return enter(player, findPublicHall());
    }

    /** Opens the player's own hall. It is a scene of their world, so co-op guests can come along. */
    public static Retcode createHall(Player player, PrivateHall wanted) {
        var hall = GameData.getBeyondHallDataMap().get(wanted.getTemplate());
        if (hall == null || hall.isPublic()) return Retcode.RET_HALL_ARCHIVE_NOT_EXIST;
        if (player.getWorld() != null && player.getWorld().getHost() != player)
            return Retcode.RET_NOT_IN_SELF_SCENE;
        var before = player.getPrivateHall();
        player.setPrivateHall(wanted);
        var result = Retcode.RET_HALL_JOIN_SCENE_FAIL;
        try {
            result = enter(player, destination(hall.getMainSceneId()));
        } finally {
            if (result != Retcode.RET_SUCC) player.setPrivateHall(before);
        }
        return result;
    }

    /** Only the owner decides who may come in. */
    public static Retcode changeAuthMode(
            Player player, _BeyondHallAuthMode.Value mode, long passcode) {
        return change(
                player,
                hall -> hall.setAuth(mode, passcode),
                (guid, hall) -> new PacketBeyondHallChangeNotify(guid, hall.getAuthMode()));
    }

    public static Retcode changeTags(Player player, List<Integer> tags) {
        return change(
                player,
                hall -> hall.setTags(tags),
                (guid, hall) -> new PacketBeyondHallChangeNotify(guid, hall.getTags()));
    }

    public static Retcode changeMusic(Player player, int music) {
        if (!GameData.getHomeWorldBgmDataMap().containsKey(music))
            return Retcode.RET_HALL_BGM_ID_NOT_FOUND;
        return change(
                player,
                hall -> hall.setMusic(music),
                (guid, hall) -> new PacketBeyondHallChangeNotify(guid, hall.getMusic()));
    }

    public static Retcode changeDescription(Player player, String description) {
        return change(
                player,
                hall -> hall.setDescription(description),
                (guid, hall) -> new PacketBeyondHallChangeNotify(guid, hall.getDescription()));
    }

    /** Only the owner may change the hall, and only while being in it. */
    private static Retcode change(
            Player player,
            Consumer<PrivateHall> change,
            BiFunction<Long, PrivateHall, BasePacket> notify) {
        var hall = ownHall(player);
        if (hall == null) return Retcode.RET_HALL_NOT_IN_PLAY_SCENE;
        change.accept(hall);
        player.save();
        var packet = notify.apply(PacketBeyondHallDataNotify.hallGuid(player), hall);
        for (var member : player.getScene().getPlayers()) member.sendPacket(packet);
        return Retcode.RET_SUCC;
    }

    /** The hall this player opened, while they are in it themselves. */
    public static PrivateHall ownHall(Player player) {
        var hall = player.getPrivateHall();
        if (hall == null || player.getWorld() == null || player.getWorld().getHost() != player)
            return null;
        var data = GameData.getBeyondHallDataMap().get(hall.getTemplate());
        return data != null && data.getMainSceneId() == player.getSceneId() ? hall : null;
    }

    /** The online players whose open hall somebody else can visit. */
    public static List<Player> openHalls(Player visitor) {
        return visitor.getServer().getPlayers().values().stream()
                .filter(owner -> owner != visitor && ownHall(owner) != null)
                .toList();
    }

    /** Whether the game has to ask this visitor for the password first. */
    public static boolean needsPasscode(Player visitor, long guid) {
        return openHalls(visitor).stream()
                .filter(owner -> PacketBeyondHallDataNotify.hallGuid(owner) == guid)
                .map(BeyondHallSystem::ownHall)
                .anyMatch(
                        hall ->
                                hall != null
                                        && refusal(hall, visitor.getUid(), -1)
                                                == Retcode.RET_HALL_INCORRECT_PASSCODE);
    }

    /** Visits the hall of another player. It works like co-op, so its limit counts here too. */
    public static Retcode joinHall(Player visitor, long guid, long passcode) {
        var owner =
                openHalls(visitor).stream()
                        .filter(other -> PacketBeyondHallDataNotify.hallGuid(other) == guid)
                        .findFirst()
                        .orElse(null);
        if (owner == null) return Retcode.RET_HALL_OFFLINE;
        if (visitor.getWorld() == owner.getWorld() && visitor.getSceneId() == owner.getSceneId())
            return Retcode.RET_HALL_ALREADY_IN_HALL;
        var hall = ownHall(owner);
        var refusal = refusal(hall, visitor.getUid(), passcode);
        if (refusal != Retcode.RET_SUCC) return refusal;
        if (visitor.getSceneLoadState() != SceneLoadState.LOADED
                || owner.getSceneLoadState() != SceneLoadState.LOADED)
            return Retcode.RET_PLAYER_IS_ENTER_SCENE;
        if (visitor.getWorld().getPlayerCount() > 1)
            return Retcode.RET_HALL_MY_WORLD_HAS_OTHER_PLAYERS;
        rememberOrigin(visitor);
        if (!visitor.getServer().getMultiplayerSystem().enterWorld(owner, visitor))
            return Retcode.RET_HALL_PLAYER_FULL;
        // An invitation is good for one visit.
        hall.getInvited().remove(visitor.getUid());
        return Retcode.RET_SUCC;
    }

    /** Asks an online player to come over; this also opens the door for them. */
    public static Retcode invite(Player owner, int uid) {
        var hall = ownHall(owner);
        if (hall == null) return Retcode.RET_HALL_NOT_IN_PLAY_SCENE;
        var target = owner.getServer().getPlayerByUid(uid);
        if (target == null || target == owner) return Retcode.RET_HALL_INVITEE_NOT_ONLINE;
        hall.getInvited().add(uid);
        target.sendPacket(new PacketBeyondHallInviteNotify(owner));
        return Retcode.RET_SUCC;
    }

    /** The invited player comes over, or stays outside. */
    public static Retcode answerInvitation(Player player, int ownerUid, boolean agree) {
        var owner = player.getServer().getPlayerByUid(ownerUid);
        var hall = owner == null ? null : ownHall(owner);
        if (hall == null) return agree ? Retcode.RET_HALL_OFFLINE : Retcode.RET_SUCC;
        if (!agree) {
            hall.getInvited().remove(player.getUid());
            return Retcode.RET_SUCC;
        }
        return joinHall(player, PacketBeyondHallDataNotify.hallGuid(owner), 0);
    }

    static Retcode refusal(PrivateHall hall, int uid, long passcode) {
        if (hall.getInvited().contains(uid)) return Retcode.RET_SUCC;
        return switch (hall.getAuthMode()) {
            case HallAuthModeOnlyInvite -> Retcode.RET_HALL_AUTH_CHECK_FAILED;
            case HallAuthModeNeedPasscode ->
                    hall.getPasscode() == passcode
                            ? Retcode.RET_SUCC
                            : Retcode.RET_HALL_INCORRECT_PASSCODE;
            default -> Retcode.RET_SUCC;
        };
    }

    private static void rememberOrigin(Player player) {
        if (isHallScene(player.getSceneId())) return;
        player.setPrevSceneForBeyond(player.getSceneId());
        player.setPrevPosForBeyond(player.getPosition().clone());
        player.setPrevRotForBeyond(player.getRotation().clone());
        player.save();
    }

    private static Retcode enter(Player player, Optional<TeleportProperties> destination) {
        if (player.getWorld() == null || player.getScene() == null)
            return Retcode.RET_CUR_SCENE_IS_NULL;
        if (player.getSceneLoadState() != SceneLoadState.LOADED)
            return Retcode.RET_PLAYER_IS_ENTER_SCENE;
        var type = player.getScene().getSceneType();
        if (type == SceneType.SCENE_HOME_WORLD || type == SceneType.SCENE_HOME_ROOM)
            return Retcode.RET_NOT_IN_SELF_SCENE;

        if (destination.isEmpty()) return Retcode.RET_HALL_SCENE_EMPTY;
        var properties = destination.get();
        if (properties.getSceneId() == player.getSceneId())
            return Retcode.RET_HALL_CANT_ENTER_CURRENT_SCENE_AGAIN;
        int originScene = player.getSceneId();
        var originPosition = player.getPosition().clone();
        var originRotation = player.getRotation().clone();
        if (!player.getWorld().transferPlayerToScene(player, properties))
            return Retcode.RET_HALL_JOIN_SCENE_FAIL;
        if (!isHallScene(originScene)) {
            player.setPrevSceneForBeyond(originScene);
            player.setPrevPosForBeyond(originPosition);
            player.setPrevRotForBeyond(originRotation);
            player.save();
        }
        return Retcode.RET_SUCC;
    }

    public static boolean isHallScene(int sceneId) {
        return GameData.getBeyondHallDataMap().values().stream()
                .anyMatch(hall -> hall.getMainSceneId() == sceneId);
    }

    public static void onSceneEntryDone(Player player) {
        BeyondAvatarSystem.onSceneEntryDone(player);
        GameData.getBeyondHallDataMap().values().stream()
                .filter(hall -> hall.getMainSceneId() == player.getSceneId())
                .findFirst()
                .ifPresent(hall -> {
                    // Players who never created this hall still need settings for it.
                    if (!hall.isPublic()
                            && player.getWorld().getHost() == player
                            && ownHall(player) == null)
                        player.setPrivateHall(PrivateHall.withDefaults(hall.getId()));
                    // Everybody in the hall sees the new list of the people in it.
                    for (var member : player.getScene().getPlayers())
                        if (member != player)
                            member.sendPacket(new PacketBeyondHallDataNotify(member));
                    player.sendPacket(new PacketBeyondHallDataNotify(player));
                    var own = ownHall(player);
                    if (own != null)
                        player.sendPacket(
                                new PacketBeyondHallDescriptionStateNotify(
                                        PacketBeyondHallDataNotify.hallGuid(player),
                                        own.getDescription()));
                    player.sendPacket(new PacketBeyondHallSceneInfoNotify(hall));
                    player.sendPacket(new PacketBeyondHallUnlockNotify());
                });
    }

    /** The others in a hall see that somebody is gone. */
    public static void onPlayerLeft(Scene scene) {
        if (!isHallScene(scene.getId())) return;
        for (var member : scene.getPlayers())
            if (member.getSceneLoadState() == SceneLoadState.LOADED)
                member.sendPacket(new PacketBeyondHallDataNotify(member));
    }

    public static Retcode leaveHall(Player player) {
        if (player.getWorld() == null || !isHallScene(player.getSceneId()))
            return Retcode.RET_HALL_NOT_IN_PLAY_SCENE;
        if (player.getSceneLoadState() != SceneLoadState.LOADED)
            return Retcode.RET_PLAYER_IS_ENTER_SCENE;
        int sceneId = player.getPrevSceneForBeyond();
        var position = player.getPrevPosForBeyond();
        var rotation = player.getPrevRotForBeyond();
        var sceneData = GameData.getSceneDataMap().get(sceneId);
        if (sceneData == null
                || sceneData.getSceneType() != SceneType.SCENE_WORLD
                || !validPosition(position)) {
            // Covers halls entered with an earlier JAR, whose entry point was not recorded.
            sceneId = 3;
            if (!GameData.getSceneDataMap().containsKey(sceneId))
                return Retcode.RET_INVALID_SCENE_ID;
            var meta = ScriptLoader.getSceneMeta(sceneId);
            if (meta == null || meta.config == null || !validPosition(meta.config.resolveBornPos()))
                return Retcode.RET_INVALID_SCENE_ID;
            position = meta.config.resolveBornPos();
            rotation = meta.config.resolveBornRot();
        }
        var properties =
                TeleportProperties.builder()
                        .sceneId(sceneId)
                        .teleportTo(position.clone())
                        .teleportRot(validPosition(rotation) ? rotation.clone() : null)
                        .teleportType(TeleportType.INTERNAL)
                        .enterReason(EnterReason.ClientTransmit)
                        .enterType(EnterType.EnterType_ENTER_JUMP)
                        .build();
        // A visitor goes back to their own Teyvat, not to that of the owner.
        boolean left =
                player.getWorld().getHost() != player && player.getWorld().isMultiplayer()
                        ? player.getServer()
                                .getMultiplayerSystem()
                                .leaveCoop(
                                        player,
                                        sceneId,
                                        properties.getTeleportTo(),
                                        properties.getTeleportRot())
                        : player.getWorld().transferPlayerToScene(player, properties);
        if (!left) return Retcode.RET_HALL_JOIN_SCENE_FAIL;
        player.setPrevSceneForBeyond(0);
        player.setPrevPosForBeyond(null);
        player.setPrevRotForBeyond(null);
        player.save();
        return Retcode.RET_SUCC;
    }

    /** Prefer the first available public theme, using its own loaded transfer point. */
    static Optional<TeleportProperties> findPublicHall() {
        return GameData.getBeyondHallDataMap().values().stream()
                .filter(BeyondHallData::isPublic)
                .sorted(Comparator.comparingInt(BeyondHallData::getId))
                .flatMap(hall -> destination(hall.getMainSceneId()).stream())
                .findFirst();
    }

    private static Optional<TeleportProperties> destination(int sceneId) {
        var scene = GameData.getSceneDataMap().get(sceneId);
        if (scene == null || scene.getSceneType() != SceneType.SCENE_ROOM) return Optional.empty();
        return GameData.getScenePointEntryMap().values().stream()
                .filter(entry -> entry.getSceneId() == sceneId)
                .filter(entry -> entry.getPointData().isUnlocked())
                .filter(entry -> validPosition(entry.getPointData().getTranPos()))
                .sorted(Comparator.comparingInt(entry -> entry.getPointData().getId()))
                .findFirst()
                .map(BeyondHallSystem::teleportProperties);
    }

    private static TeleportProperties teleportProperties(ScenePointEntry entry) {
        var point = entry.getPointData();
        return TeleportProperties.builder()
                .sceneId(entry.getSceneId())
                .teleportTo(point.getTranPos().clone())
                .teleportRot(validPosition(point.getTranRot()) ? point.getTranRot().clone() : null)
                .teleportType(TeleportType.INTERNAL)
                .enterReason(EnterReason.ClientTransmit)
                .enterType(EnterType.EnterType_ENTER_HALL)
                .build();
    }

    private static boolean validPosition(Position position) {
        return position != null
                && Float.isFinite(position.getX())
                && Float.isFinite(position.getY())
                && Float.isFinite(position.getZ());
    }
}
