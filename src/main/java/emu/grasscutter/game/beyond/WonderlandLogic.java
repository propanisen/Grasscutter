package emu.grasscutter.game.beyond;

import com.google.protobuf.InvalidProtocolBufferException;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.game.beyond.graph.*;
import emu.grasscutter.game.beyond.graph.GraphValues.Vec;
import emu.grasscutter.game.entity.*;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.player.Player.SceneLoadState;
import emu.grasscutter.game.props.FightProperty;
import emu.grasscutter.game.world.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondGraph.*;
import emu.grasscutter.net.proto.EnterTypeOuterClass.EnterType;
import emu.grasscutter.server.packet.send.PacketPlayerGameTimeNotify;
import emu.grasscutter.utils.JsonUtils;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * A level from the editor while it is played. The game draws what never changes in it; everything
 * that moves, can be used or has logic of its own is put into the scene here.
 */
public final class WonderlandLogic implements GraphHost {
    private static final int TICK_MILLIS = 200;

    private record Model(int id, int gadgetId) {}

    /** What the editor offers. Many of them look like another one. */
    private record Offered(
            int id, @com.google.gson.annotations.SerializedName("BCFBDGMAHPK") int model) {}

    private static volatile Map<Integer, Integer> models;

    private record MonsterKind(
            @com.google.gson.annotations.SerializedName("BCFBDGMAHPK") int kind, int monsterId) {}

    private static volatile Map<Integer, Integer> monsters;

    private record Defeat(int entity, int killer) {}

    private final Queue<Defeat> defeats = new ConcurrentLinkedQueue<>();

    private final Scene scene;
    private final WonderlandLevel level;
    private final GraphMachine machine;
    private final Map<GraphEntity, GameEntity> shown = new java.util.concurrent.ConcurrentHashMap<>();
    private final Set<Integer> joined = new HashSet<>();
    private boolean started;

    /**
     * What the logic wants to change in the game. It is done when the logic has let go of its lock:
     * the scene has one too, and somebody who holds that one may be asking the logic something.
     */
    private final Queue<Runnable> work = new ConcurrentLinkedQueue<>();

    private final AtomicBoolean working = new AtomicBoolean();

    private static final long TIME_MILLIS = 5000;
    private volatile boolean ownTime;
    private long timeSent;

    private WonderlandLogic(Scene scene, WonderlandLevel level, _GraphLevelFile file) {
        this.scene = scene;
        this.level = level;
        this.machine = new GraphMachine(file, this, WonderlandLogic::model, WonderlandLogic::monster);
    }

    /** Gets the logic of the level ready. It starts when the first player has arrived. */
    static void begin(Scene scene, WonderlandLevel level, byte[] file) {
        var before = scene.getWonderlandLogic();
        if (before != null && before.level == level && before.isPlayed()) return;
        end(scene);
        try {
            var logic = new WonderlandLogic(scene, level, _GraphLevelFile.parseFrom(file));
            scene.setWonderlandLogic(logic);
            logic.keepRunning();
        } catch (InvalidProtocolBufferException e) {
            Grasscutter.getLogger().warn("Cannot read the logic of {}", level.name(), e);
        }
    }

    static void end(Scene scene) {
        var logic = scene.getWonderlandLogic();
        if (logic == null) return;
        scene.setWonderlandLogic(null);
        logic.machine.close();
        logic.machine.entities().forEach(logic::hide);
        logic.work();
    }

    private boolean isPlayed() {
        return this.scene.getPlayers().stream().anyMatch(this::plays);
    }

    private boolean belongs(Player player) {
        var run = player.getBeyondLevel();
        return run != null && run.getLevel() == this.level;
    }

    private boolean plays(Player player) {
        return this.belongs(player) && player.getSceneLoadState() == SceneLoadState.LOADED;
    }

    private void keepRunning() {
        BeyondLevelSystem.laterMillis(
                TICK_MILLIS,
                () -> {
                    if (this.scene.getWonderlandLogic() != this) return;
                    try {
                        this.tick();
                    } catch (RuntimeException e) {
                        Grasscutter.getLogger().warn("The logic of {} failed", this.level.name(), e);
                    }
                    this.keepRunning();
                });
    }

    private void after(Runnable change) {
        this.work.add(change);
    }

    /** Must not be called by somebody who holds the lock of the logic. */
    private void work() {
        while (!this.work.isEmpty() && this.working.compareAndSet(false, true)) {
            try {
                for (var next = this.work.poll(); next != null; next = this.work.poll()) next.run();
            } catch (RuntimeException e) {
                Grasscutter.getLogger().warn("The logic of {} failed", this.level.name(), e);
            } finally {
                this.working.set(false);
            }
        }
    }

    /** The minutes a player sees on the clock: those of the level if it has set a time, else those of the world. */
    public static long gameMinutes(Player player) {
        long minutes = player.getWorld().getTotalGameTimeMinutes();
        var logic = player.getScene() == null ? null : player.getScene().getWonderlandLogic();
        return logic == null || !logic.ownTime ? minutes : atHours(minutes, logic.machine.hours());
    }

    static long atHours(long minutes, float hours) {
        return minutes - minutes % 1440 + (long) (hours * 60);
    }

    @Override
    public void timeChanged(float hours, float speed) {
        this.ownTime = true;
        this.after(this::sendTime);
    }

    private void sendTime() {
        this.timeSent = System.currentTimeMillis();
        this.scene.getPlayers().forEach(player -> player.sendPacket(new PacketPlayerGameTimeNotify(player)));
    }

    private void tick() {
        var players = this.scene.getPlayers().stream().filter(this::plays).toList();
        // Somebody who is moved to another place loads the scene again and is not gone
        if (players.isEmpty()
                && (!this.started || this.scene.getPlayers().stream().noneMatch(this::belongs))) {
            if (this.started) end(this.scene);
            return;
        }
        long now = System.currentTimeMillis();
        if (!this.started) {
            this.started = true;
            this.machine.start(now);
            this.work();
        }
        for (var player : players) {
            if (this.joined.add(player.getUid())) this.join(player);
            else this.moved(player, now);
        }
        for (var defeat = this.defeats.poll(); defeat != null; defeat = this.defeats.poll())
            this.machine.defeated(defeat.entity(), defeat.killer());
        this.machine.tick(now);
        // The clock of the game goes on by itself, that of the level can be faster, slower or stand still
        if (this.ownTime && now - this.timeSent >= TIME_MILLIS) this.after(this::sendTime);
        this.work();
    }

    private void join(Player player) {
        this.machine.join(player.getUid(), vec(player.getPosition()));
        this.work();
        this.updateIds(player);
        var packet = new BasePacket(PacketOpcodes._BeyondEntityListNotify);
        packet.setData(
                _GraphEntityListNotify.newBuilder()
                        .addEntityList(
                                this.machine.describe(
                                        this.machine.level(),
                                        this.scene.getWorld().getLevelEntityId())));
        player.sendPacket(packet);
        this.machine.entities().forEach(entity -> entity.getClocks().values().forEach(this::clockChanged));
    }

    /** The figure gets a new number whenever the scene is loaded. */
    private void updateIds(Player player) {
        this.machine.level().setEntityId(this.scene.getWorld().getLevelEntityId());
        var avatar = player.getTeamManager().getCurrentAvatarEntity();
        this.machine.setIds(
                player.getUid(),
                player.getTeamManager().getEntity().getId(),
                avatar == null ? 0 : avatar.getId());
    }

    /** What the game has to know about the player before the scene is there. */
    public static Optional<_GraphEntityInfo> describePlayer(Player player) {
        return ready(player)
                .map(logic -> logic.machine.playerOf(player.getUid()))
                .map(entity -> describe(player, entity, player.getTeamManager().getEntity().getId()));
    }

    public static Optional<_GraphEntityInfo> describeCharacter(Player player) {
        var avatar = player.getTeamManager().getCurrentAvatarEntity();
        return ready(player)
                .map(logic -> logic.machine.characterOf(player.getUid()))
                .map(entity -> describe(player, entity, avatar == null ? 0 : avatar.getId()));
    }

    private static _GraphEntityInfo describe(Player player, GraphEntity entity, int entityId) {
        return player.getScene().getWonderlandLogic().machine.describe(entity, entityId);
    }

    private static final float ABOVE_GROUND = 0.5f;

    /** Where the logic of the scene lets a player begin or come back. */
    static Optional<WonderlandLevel.Point> placeOf(Player player, Scene scene) {
        return Optional.ofNullable(scene.getWonderlandLogic())
                .map(logic -> logic.machine.placeOf(player.getUid()))
                .map(
                        point ->
                                new WonderlandLevel.Point(
                                        new float[] {
                                            point.getPosition().getX(),
                                            point.getPosition().getY() + ABOVE_GROUND,
                                            point.getPosition().getZ()
                                        },
                                        new float[] {
                                            point.getRotation().getX(),
                                            point.getRotation().getY(),
                                            point.getRotation().getZ()
                                        },
                                        0));
    }

    private static Optional<WonderlandLogic> ready(Player player) {
        var run = player.getBeyondLevel();
        if (run == null || !run.getLevel().editor() || player.getScene() == null)
            return Optional.empty();
        return Optional.ofNullable(player.getScene().getWonderlandLogic())
                .filter(logic -> logic.level == run.getLevel());
    }

    private void moved(Player player, long now) {
        this.updateIds(player);
        this.machine.moved(
                player.getUid(), vec(player.getPosition()), vec(player.getRotation()), now);
    }

    /** A player has chosen something at an object in the scene. */
    public static boolean choose(Player player, int entityId, int option) {
        var logic = player.getScene() == null ? null : player.getScene().getWonderlandLogic();
        if (logic == null) return false;
        boolean chosen = logic.machine.choose(player.getUid(), entityId, option);
        logic.work();
        return chosen;
    }

    /** A player has read a text bubble to its end. */
    public static void readBubble(Player player, _GraphBubbleReq request) {
        var logic = player.getScene() == null ? null : player.getScene().getWonderlandLogic();
        if (logic == null) return;
        logic.machine.bubbleRead(
                player.getUid(),
                request.getEntityId(),
                new GraphValues.Reference(
                        request.getKind().getCategory(), request.getKind().getId()),
                request.getTimes());
        logic.work();
    }

    private static Vec vec(Position position) {
        return new Vec(position.getX(), position.getY(), position.getZ());
    }

    private static Position position(Vec vec) {
        return new Position(vec.x(), vec.y(), vec.z());
    }

    /** The scene may be locked here, so the logic only hears about it with the next tick. */
    public static void onDefeated(Scene scene, int entityId, int killerId) {
        var logic = scene.getWonderlandLogic();
        if (logic != null) logic.defeats.add(new Defeat(entityId, killerId));
    }

    private static int monster(int kind) {
        var loaded = monsters;
        if (loaded == null) {
            loaded = new HashMap<>();
            try {
                for (var monster :
                        JsonUtils.loadToList(
                                WonderlandBlocks.excel("BeyondMonsterBase"), MonsterKind.class))
                    loaded.put(monster.kind(), monster.monsterId());
            } catch (IOException | RuntimeException e) {
                Grasscutter.getLogger().warn("Cannot read the creatures of the level editor", e);
            }
            monsters = loaded;
        }
        return loaded.getOrDefault(kind, 0);
    }

    private EntityMonster creature(GraphEntity entity) {
        var data = GameData.getMonsterDataMap().get(entity.getGadget());
        if (data == null) return null;
        var battle = entity.getBattle();
        var monster =
                new EntityMonster(
                        this.scene,
                        data,
                        position(entity.getPosition()),
                        position(entity.getRotation()),
                        battle == null ? 1 : Math.max(1, battle.getLevel()));
        if (battle != null) {
            // The editor gives the values for level 1, they grow like those of every monster.
            scale(monster, FightProperty.FIGHT_PROP_MAX_HP, FightProperty.FIGHT_PROP_BASE_HP, battle.getHealth(), data.getFightProperty(FightProperty.FIGHT_PROP_BASE_HP));
            scale(monster, FightProperty.FIGHT_PROP_CUR_HP, null, battle.getHealth(), data.getFightProperty(FightProperty.FIGHT_PROP_BASE_HP));
            scale(monster, FightProperty.FIGHT_PROP_CUR_ATTACK, FightProperty.FIGHT_PROP_BASE_ATTACK, battle.getAttack(), data.getFightProperty(FightProperty.FIGHT_PROP_BASE_ATTACK));
            scale(monster, FightProperty.FIGHT_PROP_CUR_DEFENSE, FightProperty.FIGHT_PROP_BASE_DEFENSE, battle.getDefence(), data.getFightProperty(FightProperty.FIGHT_PROP_BASE_DEFENSE));
        }
        monster.setWonderlandEntity(
                () -> this.machine.describe(entity, monster.getId()));
        return monster;
    }

    private static void scale(
            EntityMonster monster, FightProperty result, FightProperty base, float wanted, float usual) {
        if (usual <= 0 || wanted <= 0) return;
        monster.setFightProperty(result, monster.getFightProperty(result) * wanted / usual);
        if (base != null)
            monster.setFightProperty(base, monster.getFightProperty(base) * wanted / usual);
    }

    private static int model(int id) {
        var loaded = models;
        if (loaded == null) {
            loaded = new HashMap<>();
            try {
                for (var model :
                        JsonUtils.loadToList(WonderlandBlocks.excel("BeyondGadgetBase"), Model.class))
                    loaded.put(model.id(), model.gadgetId());
                var gadgets = Map.copyOf(loaded);
                for (var offered :
                        JsonUtils.loadToList(
                                WonderlandBlocks.excel("BeyondOfficialEntity"), Offered.class))
                    if (gadgets.containsKey(offered.model()))
                        loaded.put(offered.id(), gadgets.get(offered.model()));
            } catch (IOException | RuntimeException e) {
                Grasscutter.getLogger().warn("Cannot read the objects of the level editor", e);
            }
            models = loaded;
        }
        return loaded.getOrDefault(id, 0);
    }

    // ---- What the logic does ----

    @Override
    public void show(GraphEntity entity) {
        this.after(
                () -> {
                    if (entity.getType() == GraphEntity.CREATION) {
                        var monster = this.creature(entity);
                        if (monster == null) return;
                        entity.setEntityId(monster.getId());
                        this.shown.put(entity, monster);
                        this.scene.addEntity(monster);
                        return;
                    }
                    if (!GameData.getGadgetDataMap().containsKey(entity.getGadget())) {
                        Grasscutter.getLogger()
                                .info("[Wonderland logic] unknown object {}", entity.getGadget());
                        return;
                    }
                    var gadget =
                            new EntityGadget(
                                    this.scene,
                                    entity.getGadget(),
                                    position(entity.getPosition()),
                                    position(entity.getRotation()));
                    entity.setEntityId(gadget.getId());
                    gadget.setWonderlandEntity(() -> this.machine.describe(entity, gadget.getId()));
                    this.shown.put(entity, gadget);
                    this.scene.addEntity(gadget);
                });
    }

    @Override
    public void hide(GraphEntity entity) {
        this.after(
                () -> {
                    var gadget = this.shown.remove(entity);
                    if (gadget != null && gadget.isAlive()) this.scene.removeEntity(gadget);
                });
    }

    @Override
    public void changed(GraphEntity entity) {
        this.after(
                () -> {
                    var gadget = this.shown.get(entity);
                    if (gadget == null) return;
                    // There is no message for this yet, so it is put there anew.
                    this.scene.removeEntity(gadget);
                    this.scene.addEntity(gadget);
                });
    }

    @Override
    public void valueChanged(GraphEntity entity, GraphVariable variable) {
        this.after(
                () -> {
                    if (entity.getEntityId() == 0) return;
                    this.send(
                            PacketOpcodes._BeyondCustomValueNotify,
                            _GraphCustomValueNotify.newBuilder()
                                    .setEntityId(entity.getEntityId())
                                    .setValue(variable.describe())
                                    .build());
                });
    }

    @Override
    public void switched(GraphEntity entity, int component, int index, boolean active) {
        if (component == GraphEntity.OPTION) {
            entity.options().stream()
                    .filter(option -> option.getIndex() == index)
                    .map(entity::describeOption)
                    .forEach(
                            option ->
                                    this.after(
                                            () ->
                                                    this.send(
                                                            PacketOpcodes._BeyondOptionNotify,
                                                            _GraphOptionNotify.newBuilder()
                                                                    .setEntityId(entity.getEntityId())
                                                                    .setOption(option)
                                                                    .build())));
            return;
        }
        this.after(
                () -> {
                    this.send(
                            PacketOpcodes._BeyondComponentSwitchNotify,
                            _GraphSwitchNotify.newBuilder()
                                    .setEntityId(entity.getEntityId())
                                    .setType(component)
                                    .addSwitchList(
                                            _GraphSwitch.newBuilder().setIndex(index).setIsActive(active))
                                    .build());
                });
    }

    @Override
    public void visibilityChanged(GraphEntity entity) {
        boolean visible = entity.isVisible();
        this.after(
                () ->
                        this.send(
                                PacketOpcodes._BeyondVisibilityNotify,
                                _GraphVisibilityNotify.newBuilder()
                                        .setEntityId(entity.getEntityId())
                                        .setIsVisible(visible)
                                        .build()));
    }

    @Override
    public void collisionChanged(GraphEntity entity) {
        var packet =
                _GraphCollisionNotify.newBuilder()
                        .setHasCollision(entity.isSolid())
                        .setIsClimbable(entity.isClimbable());
        this.after(
                () ->
                        this.send(
                                PacketOpcodes._BeyondCollisionNotify,
                                packet.setEntityId(entity.getEntityId()).build()));
    }

    @Override
    public void effectChanged(GraphEntity entity, _GraphEffect effect, boolean added) {
        this.after(
                () ->
                        this.send(
                                PacketOpcodes._BeyondEffectNotify,
                                _GraphEffectNotify.newBuilder()
                                        .setEntityId(entity.getEntityId())
                                        .setEffect(effect)
                                        .setIsAdded(added)
                                        .build()));
    }

    @Override
    public void soundChanged(GraphEntity entity, _GraphSoundInfo sound, boolean removed) {
        this.after(
                () ->
                        this.send(
                                PacketOpcodes._BeyondSoundNotify,
                                _GraphSoundNotify.newBuilder()
                                        .setEntityId(entity.getEntityId())
                                        .setIndex(sound.getSound().getIndex())
                                        .setSound(sound)
                                        .setIsRemoved(removed)
                                        .build()));
    }

    @Override
    public void soundPlayed(GraphEntity player, _GraphSound sound) {
        this.after(
                () ->
                        this.send(
                                PacketOpcodes._BeyondOneSoundNotify,
                                _GraphOneSoundNotify.newBuilder()
                                        .setEntityId(player.getEntityId())
                                        .setSound(sound)
                                        .build()));
    }

    @Override
    public void musicChanged(GraphEntity player) {
        var music = player.getMusic();
        this.after(
                () ->
                        this.player(player)
                                .ifPresent(
                                        listener -> {
                                            var packet =
                                                    new BasePacket(PacketOpcodes._BeyondMusicNotify);
                                            packet.setData(
                                                    _GraphMusicNotify.newBuilder()
                                                            .setEntityId(player.getEntityId())
                                                            .setMusic(music));
                                            listener.sendPacket(packet);
                                        }));
    }

    @Override
    public void statusChanged(GraphStatus status, StatusChange change) {
        var slot = status.describe(this.machine.now(), this.scene.getSceneTime());
        this.after(
                () ->
                        this.send(
                                PacketOpcodes._BeyondStatusNotify,
                                _GraphStatusNotify.newBuilder()
                                        .setEntityId(status.getEntity().getEntityId())
                                        .setSlot(slot)
                                        .setChange(change.ordinal())
                                        .build()));
    }

    @Override
    public void lookChanged(GraphEntity entity) {
        this.after(
                () ->
                        this.send(
                                PacketOpcodes._BeyondLookNotify,
                                _GraphLookNotify.newBuilder()
                                        .setEntityId(entity.getEntityId())
                                        .setLook(entity.getLook())
                                        .build()));
    }

    @Override
    public void labelsChanged(GraphEntity entity, int component) {
        var labels = entity.shownLabels(component);
        this.after(
                () -> {
                    if (component == GraphEntity.NAMEPLATE) {
                        var nameplates =
                                _GraphNameplateNotify.newBuilder().setEntityId(entity.getEntityId());
                        for (var label : labels)
                            nameplates.addIndexList(label.getIndex()).addKindList(label.getKind());
                        this.send(PacketOpcodes._BeyondNameplateNotify, nameplates.build());
                        return;
                    }
                    var bubble = _GraphBubbleNotify.newBuilder().setEntityId(entity.getEntityId());
                    for (var label : labels)
                        bubble.setIndex(label.getIndex()).setKind(label.getKind());
                    this.send(PacketOpcodes._BeyondBubbleNotify, bubble.build());
                });
    }

    @Override
    public void componentSwitched(GraphEntity entity, int component, boolean active) {
        this.after(
                () -> {
                    this.send(
                            PacketOpcodes._BeyondComponentActiveNotify,
                            _GraphComponentActiveNotify.newBuilder()
                                    .setEntityId(entity.getEntityId())
                                    .setType(component)
                                    .setIsActive(active)
                                    .build());
                });
    }

    @Override
    public void layoutChanged(GraphEntity player) {
        this.after(
                () -> {
                    this.send(
                            PacketOpcodes._BeyondInterfaceNotify,
                            _GraphInterfaceNotify.newBuilder()
                                    .setEntityId(player.getEntityId())
                                    .setInterface(player.describeInterface())
                                    .build());
                });
    }

    @Override
    public void controlChanged(GraphEntity player, int control, int status) {
        this.after(
                () -> {
                    this.send(
                            PacketOpcodes._BeyondControlNotify,
                            _GraphControlNotify.newBuilder()
                                    .setEntityId(player.getEntityId())
                                    .setControl(_GraphControl.newBuilder().setIndex(control).setStatus(status))
                                    .build());
                });
    }

    @Override
    public long sceneTime() {
        return this.scene.getSceneTime();
    }

    @Override
    public void motionChanged(GraphMotion motion) {
        this.after(
                () -> {
                    int id = motion.getEntity().getEntityId();
                    if (id == 0) return;
                    this.send(
                            PacketOpcodes._BeyondMoveNotify,
                            _GraphMoveNotify.newBuilder()
                                    .setEntityId(id)
                                    .setMove(this.machine.describeMotions(motion.getEntity()))
                                    .build());
                });
    }

    @Override
    public void moved(GraphEntity entity) {
        this.after(
                () -> {
                    var gadget = this.shown.get(entity);
                    if (gadget == null) return;
                    gadget.getPosition().set(position(entity.getPosition()));
                    gadget.getRotation().set(position(entity.getRotation()));
                });
    }

    @Override
    public void clockChanged(GraphClock clock) {
        this.after(
                () -> {
                    this.send(
                            PacketOpcodes._BeyondClockNotify,
                            _GraphClockNotify.newBuilder()
                                    .setEntityId(clock.getEntity().getEntityId())
                                    .setClock(clock.describe(this.machine.now(), this.scene.getSceneTime()))
                                    .build());
                });
    }

    private void send(int opcode, com.google.protobuf.Message message) {
        var packet = new BasePacket(opcode);
        packet.setData(message.toByteArray());
        this.scene.broadcastPacket(packet);
    }

    @Override
    public void teleport(GraphEntity entity, Vec position, Vec rotation) {
        this.after(
                () -> {
                    this.player(entity)
                            .ifPresent(
                                    player -> {
                                        BeyondLevelSystem.travel(
                                                player,
                                                new WonderlandLevel.Point(
                                                        array(position), array(rotation), 0),
                                                EnterType.EnterType_ENTER_GOTO);
                                        this.afterTeleport(player);
                                    });
                });
    }

    private void afterTeleport(Player player) {
        BeyondLevelSystem.laterMillis(
                TICK_MILLIS,
                () -> {
                    if (this.scene.getWonderlandLogic() != this) return;
                    if (this.plays(player)) {
                        this.machine.teleported(player.getUid());
                        this.work();
                    }
                    else if (player.isOnline()) this.afterTeleport(player);
                });
    }

    private static float[] array(Vec vec) {
        return new float[] {vec.x(), vec.y(), vec.z()};
    }

    private Optional<Player> player(GraphEntity entity) {
        return this.scene.getPlayers().stream()
                .filter(player -> player.getUid() == entity.getUid())
                .findFirst();
    }

    private Optional<GameEntity> fighter(GraphEntity entity) {
        return entity.getType() == GraphEntity.CREATION
                ? Optional.ofNullable(this.shown.get(entity))
                : this.avatar(entity).map(GameEntity.class::cast);
    }

    private Optional<EntityAvatar> avatar(GraphEntity entity) {
        return entity.getType() != GraphEntity.CHARACTER
                ? Optional.empty()
                : this.player(entity).map(player -> player.getTeamManager().getCurrentAvatarEntity());
    }

    @Override
    public float[] attributes(GraphEntity entity) {
        return this.fighter(entity)
                .map(
                        fighter ->
                                new float[] {
                                    fighter instanceof EntityAvatar avatar
                                            ? avatar.getAvatar().getLevel()
                                            : ((EntityMonster) fighter).getLevel(),
                                    fighter.getFightProperty(FightProperty.FIGHT_PROP_CUR_HP),
                                    fighter.getFightProperty(FightProperty.FIGHT_PROP_MAX_HP),
                                    fighter.getFightProperty(FightProperty.FIGHT_PROP_CUR_ATTACK),
                                    fighter.getFightProperty(FightProperty.FIGHT_PROP_BASE_ATTACK),
                                    fighter.getFightProperty(FightProperty.FIGHT_PROP_CUR_DEFENSE),
                                    fighter.getFightProperty(FightProperty.FIGHT_PROP_BASE_DEFENSE)
                                })
                .orElse(new float[7]);
    }

    @Override
    public void healthChanged(GraphEntity entity, float health) {
        this.after(
                () ->
                        this.fighter(entity)
                                .ifPresent(
                                        fighter -> {
                                            float now =
                                                    fighter.getFightProperty(
                                                            FightProperty.FIGHT_PROP_CUR_HP);
                                            if (now <= 0 && health > 0) {
                                                if (fighter instanceof EntityAvatar avatar)
                                                    avatar.getPlayer()
                                                            .getTeamManager()
                                                            .reviveDeadAvatars(1);
                                            } else if (health > now) fighter.heal(health - now);
                                            else if (health < now) fighter.damage(now - health);
                                        }));
    }

    @Override
    public String nickname(GraphEntity entity) {
        return this.player(entity).map(Player::getNickname).orElse("");
    }

    @Override
    public void settle() {
        this.after(
                () -> {
                    var results = new ArrayList<BeyondLevelSystem.Result>();
                    for (var entity : this.machine.entities())
                        if (entity.getType() == GraphEntity.PLAYER)
                            this.player(entity)
                                    .ifPresent(
                                            player ->
                                                    results.add(
                                                            new BeyondLevelSystem.Result(
                                                                    player,
                                                                    entity.result(),
                                                                    entity.ranking(),
                                                                    entity.scoreLines())));
                    BeyondLevelSystem.onSettled(results);
                });
    }

    @Override
    public void print(String text) {
        Grasscutter.getLogger().info("[Wonderland {}] {}", this.level.name(), text);
    }
}
