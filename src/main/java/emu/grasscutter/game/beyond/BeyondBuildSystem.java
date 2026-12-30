package emu.grasscutter.game.beyond;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.database.DatabaseHelper;
import emu.grasscutter.game.beyond.WonderlandLevel.*;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.player.Player.SceneLoadState;
import emu.grasscutter.net.proto.EnterTypeOuterClass.EnterType;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.VisionTypeOuterClass.VisionType;
import emu.grasscutter.utils.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

/** Building Wonderlands in the game. What is built is kept as a draft until it is saved. */
public final class BeyondBuildSystem {
    public static final int MAX_LEVELS = 20;

    /** A stone platform to stand on at the beginning. */
    private static final int FIRST_BLOCK = 80900026;

    private static final float[] FIRST_PLACE = {0, 148.4f, 0};
    private static final float[] FIRST_START = {0, 150.3f, 0};
    private static final int SECOND_FALL = 4000;

    /** The levels under construction, for a game that asks for their files. */
    private static final Map<Long, WonderlandLevel> drafts = new ConcurrentHashMap<>();

    private BeyondBuildSystem() {}

    public static Optional<WonderlandLevel> draft(long guid) {
        return Optional.ofNullable(drafts.get(guid));
    }

    /** Opens an empty Wonderland. Returns what is wrong, or null. */
    public static String create(Player player, String name) {
        var start = new Point(FIRST_START, new float[3], 0);
        var level =
                new WonderlandLevel(
                        ThreadLocalRandom.current().nextLong(1L << 59, 1L << 60),
                        1,
                        name,
                        player.getNickname(),
                        "",
                        "",
                        "Other",
                        List.of(),
                        null,
                        start,
                        FIRST_PLACE[1] - 12,
                        List.of(new Placed(FIRST_BLOCK, FIRST_PLACE, new float[3])),
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        0,
                        false,
                        false,
                        false);
        return open(player, level);
    }

    /** Opens the draft from the last time. */
    public static String resume(Player player) {
        try {
            var file = file(player);
            if (!Files.isRegularFile(file)) return "There is no draft.";
            var level = JsonUtils.loadToClass(file, WonderlandLevel.class);
            var problem = level == null ? "the file is empty" : level.problem();
            return problem == null ? open(player, level) : "The draft cannot be used: " + problem;
        } catch (IOException | RuntimeException e) {
            Grasscutter.getLogger().warn("Cannot read a Wonderland draft", e);
            return "The draft cannot be read.";
        }
    }

    public static String open(Player player, WonderlandLevel level) {
        if (player.getWorld() == null || player.getWorld().getHost() != player)
            return "You can only build in your own world.";
        if (BeyondLevelSystem.isLevelScene(player.getSceneId()))
            return "Leave this Wonderland first: build leave";
        if (!level.team() && !BeyondHallSystem.isHallScene(player.getSceneId()))
            return "Go into the Wonderland hall first: gm wonderland";
        stop(player);
        drafts.put(level.guid(), level);
        var result = BeyondLevelSystem.play(player, level);
        if (result != Retcode.RET_SUCC) {
            drafts.remove(level.guid());
            return "Not possible right now: " + result.name();
        }
        player.setBeyondDraft(new WonderlandDraft(level));
        WonderlandScenery.show(player);
        return null;
    }

    /** The end of building. The draft stays on the disk. */
    static void stop(Player player) {
        var draft = player.getBeyondDraft();
        if (draft == null) return;
        player.setBeyondDraft(null);
        drafts.remove(draft.getLevel().guid());
    }

    /** Brings the scene in line with the draft after a change and keeps the draft on the disk. */
    public static void refresh(Player player) {
        var draft = player.getBeyondDraft();
        var scene = player.getScene();
        var level = draft.getLevel();
        synchronized (scene) {
            var old = scene.getWonderlandObjects();
            var objects = new IdentityHashMap<Placed, EntityGadget>();
            var added = new ArrayList<EntityGadget>();
            for (var object : level.objects()) {
                var entity = old.get(object);
                if (entity == null) {
                    entity = BeyondLevelSystem.object(scene, object).orElse(null);
                    if (entity == null) continue;
                    added.add(entity);
                }
                objects.put(object, entity);
            }
            old.forEach(
                    (object, entity) -> {
                        if (!objects.containsKey(object))
                            scene.removeEntity(entity, VisionType.VisionType_VISION_REMOVE);
                    });
            scene.setWonderlandObjects(objects);
            scene.setWonderland(level);
            if (!added.isEmpty()) scene.addEntities(added);
        }
        restart(player);
        WonderlandScenery.show(player);
        drafts.put(level.guid(), level);
        try {
            Files.createDirectories(file(player).getParent());
            Files.writeString(file(player), WonderlandLevels.toJson(level));
        } catch (IOException e) {
            Grasscutter.getLogger().warn("Cannot keep a Wonderland draft", e);
        }
    }

    private static void restart(Player player) {
        var run = player.getBeyondLevel();
        player.setBeyondLevel(
                new WonderlandRun(player.getBeyondDraft().getLevel(), run.getOrigin()));
    }

    /** True when the player is in the scene with the own draft. */
    public static boolean isBuilding(Player player) {
        var draft = player.getBeyondDraft();
        return draft != null
                && player.getBeyondLevel() != null
                && player.getSceneLoadState() == SceneLoadState.LOADED
                && player.getScene().getWonderland() == draft.getLevel();
    }

    /** Goes the way from the start with a running clock, or back to building. */
    public static void test(Player player, boolean testing) {
        var draft = player.getBeyondDraft();
        draft.setTesting(testing);
        restart(player);
        WonderlandScenery.removeEnemies(player.getScene());
        WonderlandScenery.show(player);
        if (testing)
            BeyondLevelSystem.travel(
                    player, draft.getLevel().start(), EnterType.EnterType_ENTER_GOTO);
    }

    /** True when the step has been dealt with here: a builder has no clock. */
    static boolean onMove(Player player) {
        var draft = player.getBeyondDraft();
        if (draft == null || draft.isTesting()) return false;
        if (player.getPosition().getY() >= draft.getLevel().fallHeight()) return true;
        long now = System.currentTimeMillis();
        boolean again = now - draft.getLastFall() < SECOND_FALL;
        draft.setLastFall(now);
        BeyondLevelSystem.travel(
                player,
                again ? draft.getLevel().start() : draft.getSafe(),
                EnterType.EnterType_ENTER_GOTO);
        return true;
    }

    /** True when it was only the builder's try: that gives no rewards and no best time. */
    static boolean onFinish(Player player, long time) {
        var draft = player.getBeyondDraft();
        if (draft == null) return false;
        test(player, false);
        player.dropMessage(
                "The way works: "
                        + BeyondLevelSystem.clock(time)
                        + ". You are building again; \"build save\" puts it on the list.");
        return true;
    }

    /** Puts the draft on the list for everybody. Returns the name of its file. */
    public static String save(Player player) throws IOException {
        var draft = player.getBeyondDraft();
        var level = draft.getLevel();
        var known = WonderlandLevels.get(level.guid());
        level =
                level.withVersion(known.map(WonderlandLevel::version).orElse(0) + 1)
                        .withPublished(java.time.LocalDate.now().toString());
        var file = WonderlandLevels.save(level);
        var record = BeyondLevelSystem.record(level.guid());
        if (known.isEmpty()) {
            record.setBuilder(player.getUid());
            DatabaseHelper.saveWonderlandRecord(record);
        }
        draft.change(level);
        refresh(player);
        return file.getFileName().toString();
    }

    public static boolean isBuilder(Player player, long guid) {
        return BeyondLevelSystem.record(guid).getBuilder() == player.getUid();
    }

    public static List<WonderlandLevel> builtBy(Player player) {
        return WonderlandLevels.all().values().stream()
                .filter(level -> !level.editor() && isBuilder(player, level.guid()))
                .toList();
    }

    public static boolean exists(int block) {
        return GameData.getGadgetDataMap().containsKey(block);
    }

    private static Path file(Player player) {
        return FileUtils.getDataUserPath("wonderland-drafts/" + player.getUid() + ".json");
    }
}
