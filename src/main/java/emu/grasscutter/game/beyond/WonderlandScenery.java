package emu.grasscutter.game.beyond;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.beyond.WonderlandLevel.Placed;
import emu.grasscutter.game.entity.*;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.world.*;
import emu.grasscutter.net.proto.VisionTypeOuterClass.VisionType;
import java.util.*;

/** What appears and disappears in a Wonderland while somebody plays: signs, coins, enemies, floors. */
final class WonderlandScenery {
    /** A golden circle of light on the ground. */
    private static final int CHECKPOINT = 70390002;

    /** A red arch of light. */
    private static final int FINISH = 70390004;

    private static final int SECONDS_UNTIL_BACK = 4;
    private static final String ENEMY = "enemy";

    private WonderlandScenery() {}

    /** Brings signs and treasures in line with the way of the player. A builder sees all of them. */
    static void show(Player player) {
        var run = player.getBeyondLevel();
        var scene = player.getScene();
        if (run == null || scene == null || scene.getWonderland() != run.getLevel()) return;
        var level = run.getLevel();
        var draft = player.getBeyondDraft();
        boolean all = draft != null && !draft.isTesting();
        var wanted = new HashMap<String, Placed>();
        var way = level.way();
        for (int i = 0; i < way.size(); i++)
            if (all || i == run.getReached()) {
                var sign = new Placed(i == way.size() - 1 ? FINISH : CHECKPOINT, way.get(i).pos(), null);
                wanted.put("checkpoint " + i + Arrays.toString(sign.pos()) + sign.id(), sign);
            }
        var coins = level.coins();
        for (int i = 0; i < coins.size(); i++)
            if (all || !run.getCollected().contains(i)) {
                var coin = new Placed(coins.get(i).gadget(), coins.get(i).pos(), null);
                wanted.put("treasure " + i + Arrays.toString(coin.pos()), coin);
            }
        synchronized (scene) {
            var extras = scene.getWonderlandExtras();
            for (var key : List.copyOf(extras.keySet()))
                if (!wanted.containsKey(key) && !key.startsWith(ENEMY)) remove(scene, key);
            wanted.forEach(
                    (key, object) -> {
                        if (!extras.containsKey(key))
                            BeyondLevelSystem.object(scene, object)
                                    .ifPresent(entity -> add(scene, key, entity));
                    });
        }
    }

    /** Sends the next enemies when the last ones are gone. */
    static void nextWave(Player player, WonderlandRun run) {
        var next = run.nextWave();
        if (next.isEmpty()) return;
        var scene = player.getScene();
        var end = run.getLevel().survive() ? "" : "/" + run.getLevel().waves();
        player.dropMessage("Enemies! Wave " + run.getWave() + end);
        synchronized (scene) {
            for (var enemy : next) {
                var data = GameData.getMonsterDataMap().get(enemy.id());
                if (data == null) continue;
                var monster =
                        new EntityMonster(
                                scene,
                                data,
                                WonderlandLevel.position(enemy.pos()),
                                WonderlandLevel.position(enemy.rot()),
                                enemy.level());
                run.fight(monster.getId());
                add(scene, ENEMY + monster.getId(), monster);
            }
        }
    }

    /** An enemy that has fallen down counts as defeated. */
    static void defeatFallen(Player player, WonderlandRun run) {
        if (run.getFighting().isEmpty()) return;
        var scene = player.getScene();
        for (var id : List.copyOf(run.getFighting())) {
            var enemy = scene.getEntityById(id);
            if (enemy == null || enemy.getPosition().getY() < run.getLevel().fallHeight()) {
                if (enemy != null) remove(scene, ENEMY + id);
                if (run.defeat(id)) nextWave(player, run);
            }
        }
    }

    static void removeEnemies(Scene scene) {
        synchronized (scene) {
            for (var key : List.copyOf(scene.getWonderlandExtras().keySet()))
                if (key.startsWith(ENEMY)) remove(scene, key);
        }
    }

    /** Lets a floor vanish that somebody has stepped on. */
    static void onStep(Scene scene, WonderlandLevel level, Position feet) {
        for (var object : level.objects()) {
            if (object.vanish() == null || !WonderlandBlocks.isOn(object, feet)) continue;
            var key = "vanishing " + System.identityHashCode(object);
            synchronized (scene) {
                var entity = scene.getWonderlandObjects().get(object);
                if (entity == null || !scene.getWonderlandVanishing().add(key)) return;
            }
            BeyondLevelSystem.laterMillis(
                    (long) (object.vanish() * 1000),
                    () -> {
                        if (scene.getWonderland() != level) return;
                        swap(scene, object, false);
                        BeyondLevelSystem.laterMillis(
                                SECONDS_UNTIL_BACK * 1000L,
                                () -> {
                                    scene.getWonderlandVanishing().remove(key);
                                    if (scene.getWonderland() == level) swap(scene, object, true);
                                });
                    });
        }
    }

    private static void swap(Scene scene, Placed object, boolean back) {
        synchronized (scene) {
            var objects = scene.getWonderlandObjects();
            var old = objects.remove(object);
            if (old != null && scene.getEntityById(old.getId()) != null)
                scene.removeEntity(old, VisionType.VisionType_VISION_REMOVE);
            if (!back) return;
            BeyondLevelSystem.object(scene, object)
                    .ifPresent(
                            entity -> {
                                objects.put(object, entity);
                                scene.addEntity(entity);
                            });
        }
    }

    private static void add(Scene scene, String key, GameEntity entity) {
        scene.getWonderlandExtras().put(key, entity);
        scene.addEntity(entity);
    }

    private static void remove(Scene scene, String key) {
        var entity = scene.getWonderlandExtras().remove(key);
        if (entity != null && scene.getEntityById(entity.getId()) != null)
            scene.removeEntity(entity, VisionType.VisionType_VISION_REMOVE);
    }
}
