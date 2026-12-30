package emu.grasscutter.game.beyond;

import static emu.grasscutter.config.Configuration.GAME_INFO;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.dungeon.DungeonData;
import emu.grasscutter.database.DatabaseHelper;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.inventory.GameItem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.player.Player.SceneLoadState;
import emu.grasscutter.game.props.*;
import emu.grasscutter.game.world.Scene;
import emu.grasscutter.game.world.data.TeleportProperties;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.BeyondLevel.*;
import emu.grasscutter.net.proto.EnterTypeOuterClass.EnterType;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.event.player.PlayerTeleportEvent.TeleportType;
import emu.grasscutter.server.packet.send.*;
import emu.grasscutter.utils.LuaShell;
import java.util.Optional;

/** Going into Wonderland levels. All of them are built in the same empty scene. */
public final class BeyondLevelSystem {
    /** The dungeon of type DUNGEON_BEYOND with the empty scene "Beyond_World_01". */
    private static final int DUNGEON = 8904;

    /**
     * The dungeon for worlds with the player's own team. In a Wonderland the game lets nobody attack
     * who has no skills from the file of the level. In the empty scenes of 97, 8901 and 8908 nobody
     * can attack either, and 8901 belongs to an event. This one has a small room far below.
     */
    private static final int TEAM_DUNGEON = 2112;

    private static final int SECONDS_AFTER_FINISH = 10;

    private static final int SECONDS_OF_HEADLINE = 6;

    /** How the logic of a level says that a player has won or lost. */
    private static final int WON = 4101;

    private static final java.util.Map<Long, WonderlandRecord> RECORDS =
            new java.util.concurrent.ConcurrentHashMap<>();

    private BeyondLevelSystem() {}

    /** The part of a level file that is not empty: the level has the number 1. */
    private static final byte[] CLIENT_LEVEL = {0x0a, 0x04, 0x0a, 0x02, 0x18, 0x01};

    public static boolean isLevelScene(int sceneId) {
        return sceneId != 0 && (sceneId == sceneOf(DUNGEON) || sceneId == sceneOf(TEAM_DUNGEON));
    }

    /** Whether everybody plays with the Wonderland figure here. */
    static boolean isFigureScene(int sceneId) {
        return sceneId != 0 && sceneId == sceneOf(DUNGEON);
    }

    private static int sceneOf(int dungeonId) {
        var dungeon = GameData.getDungeonDataMap().get(dungeonId);
        return dungeon == null ? 0 : dungeon.getSceneId();
    }

    private static int dungeonOf(WonderlandLevel level) {
        return level.team() ? TEAM_DUNGEON : DUNGEON;
    }

    /**
     * Takes the player into the scene and tells the game which level belongs to it. The scene comes
     * first: a game that still has the file of the level is ready at once, and only notices that
     * while it waits for the scene.
     */
    public static Retcode start(Player player, long guid) {
        if (player.getSceneLoadState() != SceneLoadState.LOADED)
            return Retcode.RET_PLAYER_IS_ENTER_SCENE;
        var level = WonderlandLevels.get(guid);
        if (level.isEmpty() || !WonderlandLevels.isPlayable(level.get())) return Retcode.RET_FAIL;
        BeyondBuildSystem.stop(player);
        return play(player, level.get());
    }

    /** Takes the player into a level, which may still be under construction. */
    static Retcode play(Player player, WonderlandLevel level) {
        // The scene is the same for all levels, and the game does not load it a second time.
        if (isLevelScene(player.getSceneId())) return Retcode.RET_FAIL;
        var before = player.getBeyondLevel();
        player.setBeyondLevel(new WonderlandRun(level, origin(player)));
        var entered = enter(player, level);
        if (entered != Retcode.RET_SUCC) {
            player.setBeyondLevel(before);
            return entered;
        }
        WonderlandScenery.show(player);
        if (level.team()) return Retcode.RET_SUCC;
        var packet = new BasePacket(PacketOpcodes._BeyondLevelStartNotify);
        packet.setData(
                _BeyondLevelStartNotify.newBuilder()
                        .setLevel(
                                _BeyondLevelInfo.newBuilder()
                                        .setGuid(level.guid())
                                        .setVersion(level.version()))
                        .addPlayerList(
                                _BeyondLevelPlayer.newBuilder()
                                        .setUid(player.getUid())
                                        .setIndex(1)));
        player.sendPacket(packet);
        return Retcode.RET_SUCC;
    }

    static WonderlandRun.Origin origin(Player player) {
        return new WonderlandRun.Origin(
                player.getSceneId(), player.getPosition().clone(), player.getRotation().clone());
    }

    /** The line at the edge of the screen: which Wonderland this is, elsewhere the usual one. */
    public static void sendLabel(Player player) {
        var run = player.getBeyondLevel();
        if (run != null && isLevelScene(player.getSceneId())) {
            var text = "GC-Wonderland " + run.getLevel().guid() + " | UID: " + player.getUid();
            player.sendPacket(new PacketWindSeedClientNotify(UidWatermarkScript.forText(text)));
            return;
        }
        // The usual one only replaces "UID:", which is gone after a Wonderland
        String plain = "UID: " + player.getUid();
        player.sendPacket(new PacketWindSeedClientNotify(UidWatermarkScript.forText(plain)));
        player.sendPacket(new PacketWindSeedClientNotify(LuaShell.getLuaShell()));
    }

    /** Brings the player back to where the Wonderland was started, mostly a hall. */
    public static boolean leave(Player player) {
        if (BeyondEditorSystem.leave(player)) return true;
        if (player.getWorld() == null || !isLevelScene(player.getSceneId())) return false;
        if (player.getSceneLoadState() != SceneLoadState.LOADED) return true;
        var run = player.getBeyondLevel();
        // The dungeon for the own team can also be entered as such.
        if (run == null && !isFigureScene(player.getSceneId())) return false;
        if (run == null || isLevelScene(run.getOrigin().sceneId())) {
            BeyondHallSystem.findPublicHall()
                    .ifPresent(hall -> player.getWorld().transferPlayerToScene(player, hall));
            return true;
        }
        boolean left = returnTo(player, run.getOrigin());
        if (left) {
            BeyondBuildSystem.stop(player);
            player.setBeyondLevel(null);
        }
        return true;
    }

    static boolean returnTo(Player player, WonderlandRun.Origin origin) {
        if (BeyondEditorSystem.isEditorScene(origin.sceneId())) return BeyondEditorSystem.open(player);
        boolean hall = BeyondHallSystem.isHallScene(origin.sceneId());
        return player.getWorld()
                        .transferPlayerToScene(
                                player,
                                TeleportProperties.builder()
                                        .sceneId(origin.sceneId())
                                        .teleportTo(origin.position().clone())
                                        .teleportRot(origin.rotation().clone())
                                        .teleportType(TeleportType.INTERNAL)
                                        .enterReason(EnterReason.ClientTransmit)
                                        .enterType(
                                                hall
                                                        ? EnterType.EnterType_ENTER_HALL
                                                        : EnterType.EnterType_ENTER_JUMP)
                                        .build());
    }

    /** Tells the game where the file of the level is. */
    public static void sendFile(Player player, int sequence) {
        var run = player.getBeyondLevel();
        var answer = _BeyondLevelPlayFileRsp.newBuilder();
        if (run == null) answer.setRetcode(Retcode.RET_FAIL_VALUE);
        else if (BeyondEditorTrial.isTrial(run.getLevel().guid())) {
            var key = BeyondEditorFiles.key(player.getUid(), BeyondEditorFiles.Kind.TRIAL);
            answer.setUrl(BeyondEditorFiles.url(key))
                    .setSize(BeyondEditorFiles.file(key).map(file -> file.length).orElse(0))
                    .setVersion(run.getLevel().version());
        } else {
            var level = run.getLevel();
            answer.setUrl("/level/" + level.guid() + "/" + level.version())
                    .setSize(playFile(level).length)
                    .setVersion(level.version());
        }
        var packet = new BasePacket(PacketOpcodes._BeyondLevelPlayFileRsp, sequence);
        packet.setData(answer);
        player.sendPacket(packet);
    }

    /**
     * The file the game plays the level from. One from the editor has everything in it. For the
     * others the server places all objects itself, so nothing about them stands here.
     */
    public static byte[] playFile(WonderlandLevel level) {
        if (level.editor()) return BeyondEditorLevels.playFile(level);
        return _BeyondLevelPlayFile.newBuilder()
                .setGuid(level.guid())
                .setVersion(level.version())
                .setClientLevel(com.google.protobuf.ByteString.copyFrom(CLIENT_LEVEL))
                .build()
                .toByteArray();
    }

    private static byte[] logicFile(Player player, WonderlandLevel level) {
        return BeyondEditorTrial.isTrial(level.guid())
                ? BeyondEditorFiles.file(player.getUid(), BeyondEditorFiles.Kind.TRIAL)
                        .orElse(new byte[0])
                : playFile(level);
    }

    /** How a game has ended for a player. */
    record Result(
            Player player,
            int status,
            int ranking,
            java.util.List<java.util.Map.Entry<String, String>> lines) {}

    /** The logic of a level from the editor has ended the game. */
    static void onSettled(java.util.List<Result> results) {
        var order =
                results.stream()
                        .sorted(
                                java.util.Comparator.<Result>comparingInt(r -> r.status() == WON ? 0 : 1)
                                        .thenComparing(Result::ranking, java.util.Comparator.reverseOrder()))
                        .toList();
        var packet = new BasePacket(PacketOpcodes._BeyondLevelSettleNotify);
        packet.setData(settlement(order));
        for (var result : order) {
            var player = result.player();
            var run = player.getBeyondLevel();
            if (run == null) continue;
            player.sendPacket(packet);
            if (result.status() == WON && !BeyondEditorTrial.isTrial(run.getLevel().guid()))
                reward(player, run, run.finishNow(System.currentTimeMillis()));
            // The game stays on the headline and has no way out of it.
            later(
                    SECONDS_OF_HEADLINE,
                    () -> {
                        if (player.getBeyondLevel() != run) return;
                        // It pauses the world meanwhile when nobody else is there.
                        player.getWorld().setPaused(false);
                        leave(player);
                    });
        }
    }

    private static _BeyondLevelSettleNotify settlement(java.util.List<Result> order) {
        var settlement = _BeyondLevelSettleNotify.newBuilder();
        for (int i = 0; i < order.size(); i++) {
            var player = order.get(i).player();
            int status = order.get(i).status();
            var lines =
                    order.get(i).lines().stream()
                            .map(
                                    line ->
                                            _BeyondLevelSettleLine.newBuilder()
                                                    .setName(line.getKey())
                                                    .setValue(line.getValue())
                                                    .build())
                            .toList();
            settlement
                    .addPlayerList(
                            _BeyondLevelSettlePlayer.newBuilder()
                                    .setUid(player.getUid())
                                    .setFaction(1)
                                    .setStatus(status)
                                    .setRank(i + 1)
                                    .addAllLineList(lines)
                                    .setResult(
                                            _BeyondLevelSettleResult.newBuilder()
                                                    .setStatus(status)
                                                    .setRank(i + 1)))
                    .addProfileList(
                            _BeyondLevelSettleProfile.newBuilder()
                                    .setUid(player.getUid())
                                    .setNickname(player.getNickname())
                                    .setPicture(
                                            _BeyondLevelSettlePicture.newBuilder()
                                                    .setId(player.getHeadImage())));
        }
        return settlement.build();
    }

    private static Retcode enter(Player player, WonderlandLevel level) {
        DungeonData dungeon = GameData.getDungeonDataMap().get(dungeonOf(level));
        if (dungeon == null || player.getWorld() == null) return Retcode.RET_DUNGEON_ENTER_FAIL;
        var scene = player.getWorld().getSceneById(dungeon.getSceneId());
        if (scene == null) return Retcode.RET_DUNGEON_ENTER_FAIL;
        build(scene, level);
        if (level.editor()) WonderlandLogic.begin(scene, level, logicFile(player, level));
        player.getTeamManager().healAllAvatars();
        var entered = travel(
                        player,
                        WonderlandLogic.placeOf(player, scene).orElse(level.start()),
                        level.team()
                                ? EnterType.EnterType_ENTER_DUNGEON
                                : EnterType.EnterType_ENTER_BEYOND);
        return entered ? Retcode.RET_SUCC : Retcode.RET_DUNGEON_ENTER_FAIL;
    }

    static boolean travel(Player player, WonderlandLevel.Point point, EnterType type) {
        boolean entering = type != EnterType.EnterType_ENTER_GOTO;
        int dungeon = dungeonOf(player.getBeyondLevel().getLevel());
        return player.getWorld()
                .transferPlayerToScene(
                        player,
                        TeleportProperties.builder()
                                .sceneId(sceneOf(dungeon))
                                .dungeonId(dungeon)
                                .teleportTo(point.place())
                                .teleportRot(point.rotation())
                                .teleportType(
                                        entering ? TeleportType.DUNGEON : TeleportType.INTERNAL)
                                .enterReason(
                                        entering
                                                ? EnterReason.DungeonEnter
                                                : EnterReason.DungeonReviveOnWaypoint)
                                .enterType(type)
                                .build());
    }

    /** Puts the objects of the level into the scene, in place of those of another level. */
    private static void build(Scene scene, WonderlandLevel level) {
        synchronized (scene) {
            if (scene.getWonderland() == level) return;
            for (var entity : java.util.List.copyOf(scene.getEntities().values()))
                if (entity instanceof EntityGadget) scene.removeEntity(entity);
            scene.setWonderlandExtras(new java.util.HashMap<>());
            scene.setWonderland(level);
            var objects = new java.util.IdentityHashMap<WonderlandLevel.Placed, EntityGadget>();
            for (var object : level.objects())
                object(scene, object).ifPresent(entity -> objects.put(object, entity));
            scene.setWonderlandObjects(objects);
            scene.addEntities(java.util.List.copyOf(objects.values()));
        }
    }

    static Optional<EntityGadget> object(Scene scene, WonderlandLevel.Placed object) {
        if (!GameData.getGadgetDataMap().containsKey(object.id())) return Optional.empty();
        return Optional.of(
                new EntityGadget(
                        scene,
                        object.id(),
                        WonderlandLevel.position(object.pos()),
                        WonderlandLevel.position(object.rot())));
    }

    /** Called for every step of a player's character. */
    public static void onMove(Player player) {
        var run = player.getBeyondLevel();
        if (run == null || player.getSceneLoadState() != SceneLoadState.LOADED) return;
        var scene = player.getScene();
        if (scene == null || scene.getWonderland() != run.getLevel()) return;
        if (BeyondBuildSystem.onMove(player)) return;
        long now = System.currentTimeMillis();
        WonderlandScenery.defeatFallen(player, run);
        if (run.getStartTime() > 0 && run.getFinishTime() == 0)
            WonderlandScenery.onStep(scene, run.getLevel(), player.getPosition());
        switch (run.move(player.getPosition(), now)) {
            case FELL, HURT -> respawn(player, run);
            case STARTED -> {
                WonderlandScenery.nextWave(player, run);
                // A player who stands still has to notice the end of the time, too.
                int limit = run.getLevel().timeLimit();
                if (limit > 0) {
                    player.dropMessage(
                            (run.getLevel().survive() ? "Hold out for " : "You have ")
                                    + clock(limit * 1000L)
                                    + ".");
                    long start = run.getStartTime();
                    later(
                            limit + 1,
                            () -> {
                                if (player.getBeyondLevel() == run && run.getStartTime() == start)
                                    onMove(player);
                            });
                }
            }
            case TIME_UP -> {
                player.dropMessage("Time is up. Try again!");
                respawn(player, run);
            }
            // The game shows no banners in Wonderlands, only the chat.
            case CHECKPOINT -> player.dropMessage(
                    "Checkpoint "
                            + run.getReached()
                            + "/"
                            + run.getLevel().way().size()
                            + " - "
                            + clock(run.time(now)));
            case TREASURE -> player.dropMessage(
                    "Treasure "
                            + run.getCollected().size()
                            + "/"
                            + run.getLevel().coins().size()
                            + " - "
                            + clock(run.time(now)));
            case NOT_DONE -> player.dropMessage("Still to do: " + run.left());
            case FINISHED -> {
                WonderlandScenery.removeEnemies(scene);
                finish(player, run, run.time(now));
            }
            default -> {
                return;
            }
        }
        WonderlandScenery.show(player);
    }

    private static void respawn(Player player, WonderlandRun run) {
        var team = player.getTeamManager();
        team.reviveDeadAvatars(1);
        team.healAllAvatars();
        if (run.getWave() == 0) WonderlandScenery.removeEnemies(player.getScene());
        if (run.getLevel().survive())
            player.dropMessage("Back at the start. The clock starts when you leave it.");
        travel(
                player,
                WonderlandLogic.placeOf(player, player.getScene()).orElse(run.respawn()),
                EnterType.EnterType_ENTER_GOTO);
    }

    /** True when the defeat of the whole team has been dealt with here. */
    public static boolean onTeamDefeated(Player player) {
        var run = player.getBeyondLevel();
        if (run == null
                || player.getScene() == null
                || player.getScene().getWonderland() != run.getLevel()) return false;
        // The game needs a moment for the figure that falls down.
        later(
                2,
                () -> {
                    if (player.getBeyondLevel() != run) return;
                    run.defeated();
                    respawn(player, run);
                    WonderlandScenery.show(player);
                });
        return true;
    }

    /** Called for every monster that dies. */
    public static void onMonsterDeath(Scene scene, int entityId) {
        if (scene.getWonderland() == null) return;
        for (var player : scene.getPlayers()) {
            var run = player.getBeyondLevel();
            if (run == null || !run.defeat(entityId)) continue;
            WonderlandScenery.nextWave(player, run);
            onMove(player);
        }
    }

    static void later(int seconds, Runnable task) {
        laterMillis(seconds * 1000L, task);
    }

    static void laterMillis(long millis, Runnable task) {
        int ticks = (int) Math.max(1, millis / Math.max(1, GAME_INFO.tickRateMs));
        Grasscutter.getGameServer().getScheduler().scheduleDelayedTask(task, ticks);
    }

    static WonderlandRecord record(long guid) {
        return RECORDS.computeIfAbsent(guid, DatabaseHelper::getWonderlandRecord);
    }

    /** The average of the players' best times in seconds, 0 when nobody has finished yet. */
    public static long averageSeconds(long guid) {
        return record(guid).average() / 1000;
    }

    private static void finish(Player player, WonderlandRun run, long time) {
        if (BeyondBuildSystem.onFinish(player, time)) return;
        var level = run.getLevel();
        long before = reward(player, run, time);
        player.dropMessage(
                level.name()
                        + " finished: "
                        + clock(time)
                        // Everybody who holds out has the same time.
                        + (level.survive()
                                ? ""
                                : before == 0 || time < before
                                        ? " - new best time"
                                        : " - best time " + clock(before)));
        player.dropMessage(
                "Back in " + SECONDS_AFTER_FINISH + " seconds. Jump down for another try.");
        later(
                SECONDS_AFTER_FINISH,
                () -> {
                    // A fall after the finish has started the clock anew.
                    if (player.getBeyondLevel() == run && run.getFinishTime() > 0) leave(player);
                });
    }

    /** Notes the time and gives the rewards of the first time. Returns the best time so far. */
    private static long reward(Player player, WonderlandRun run, long time) {
        var level = run.getLevel();
        var record = record(level.guid());
        long before = record.add(player.getUid(), time);
        var rewards = level.firstRewards();
        boolean rewarded = !rewards.isEmpty() && record.reward(player.getUid());
        DatabaseHelper.saveWonderlandRecord(record);
        if (rewarded) give(player, rewards);
        return before;
    }

    private static void give(Player player, java.util.List<GameItem> rewards) {
        for (var item : rewards)
            if (!BeyondInventorySystem.grant(player, item.getItemId(), item.getCount()))
                player.getInventory().addItem(item);
        player.sendPacket(new PacketItemAddHintNotify(rewards, ActionReason.DungeonFirstPass));
    }

    static String clock(long millis) {
        return String.format(
                java.util.Locale.ROOT,
                "%d:%02d.%d",
                millis / 60000,
                millis / 1000 % 60,
                millis / 100 % 10);
    }

    /** What the game needs to know to build the level in the scene it is about to load. */
    public static Optional<_BeyondLevelScene> sceneInfo(Player owner, int sceneId) {
        var run = owner.getBeyondLevel();
        if (run == null || sceneId != sceneOf(DUNGEON)) return Optional.empty();
        return Optional.of(
                _BeyondLevelScene.newBuilder()
                        .setIsTrial(BeyondEditorTrial.isTrial(run.getLevel().guid()))
                        .setLevel(
                                _BeyondLevelInfo.newBuilder()
                                        .setGuid(run.getLevel().guid())
                                        .setVersion(run.getLevel().version()))
                        .build());
    }
}
