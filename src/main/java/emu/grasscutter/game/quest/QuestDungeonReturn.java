package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.dungeons.enums.DungeonType;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.enums.QuestContent;
import emu.grasscutter.game.quest.enums.QuestExec;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.game.world.Scene;
import emu.grasscutter.game.world.SceneDummyPoints;
import emu.grasscutter.scripts.SceneScriptIndex;
import java.util.Collection;
import java.util.Comparator;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import javax.annotation.Nullable;

/**
 * Sends a quest back to "enter the domain" when the player left the domain too early.
 *
 * <p>The steps inside a quest domain name the entering step to roll back to when the player leaves.
 * In some quests the first hidden steps after entering do not, so leaving during those kept the
 * quest on a step that can only go on inside, without a marker for the entrance.
 */
public final class QuestDungeonReturn {
    private static final Set<QuestContent> LEAVING =
            Set.of(
                    QuestContent.QUEST_CONTENT_FAIL_DUNGEON,
                    QuestContent.QUEST_CONTENT_ENTER_MY_WORLD,
                    QuestContent.QUEST_CONTENT_ENTER_MY_WORLD_SCENE,
                    QuestContent.QUEST_CONTENT_LEAVE_SCENE);

    private static final int SECONDS_BEFORE_LEAVING = 4;

    private QuestDungeonReturn() {}

    /** The cathedral stealth room cannot keep its temporary state across a login. */
    @Nullable public static GameQuest prepareRoomLogin(Player player) {
        if (!QuestManager.isQuestingActive() || player.getSceneId() != 1005) return null;
        var entering = interruptedLyreEntry(player.getQuestManager().getMainQuestById(375));
        if (entering == null) return null;

        // Use the same authored transmission that being caught by a guard uses.
        var data = GameData.getTeleportDataMap().get(37504);
        if (data == null || data.getTransmit_points() == null) return null;
        for (var point : data.getTransmit_points()) {
            if (point == null || point.getPoint_id() != 1 || point.getScene_id() != 1008)
                continue;
            var position = new SceneDummyPoints().resolve(point.getScene_id(), point.getPos());
            if (position == null || !GameData.getSceneDataMap().containsKey(point.getScene_id()))
                return null;
            player.setSceneId(point.getScene_id());
            player.getPosition().set(position);
            return entering;
        }
        return null;
    }

    @Nullable static GameQuest interruptedLyreEntry(GameMainQuest main) {
        if (main == null || main.getParentQuestId() != 375 || main.isFinished()) return null;
        var entering = main.getChildQuestById(37502);
        var stealth = main.getChildQuestById(37503);
        var caught = main.getChildQuestById(37504);
        if (entering == null || stealth == null || caught == null
                || entering.getState() != QuestState.QUEST_STATE_FINISHED) return null;
        if (stealth.getState() == QuestState.QUEST_STATE_UNFINISHED
                || (stealth.getState() == QuestState.QUEST_STATE_FAILED
                        && caught.getState() == QuestState.QUEST_STATE_UNFINISHED)) return entering;
        return null;
    }

    /**
     * A copy of the open world made for a quest and a room for a talk have no end of their own: when
     * the quest goes on somewhere else, the player is brought out after a moment.
     */
    static void onStepFinished(GameQuest step) {
        var main = step.getMainQuest();
        var player = main == null ? null : main.getOwner();
        var scene = player == null ? null : player.getScene();
        if (scene == null || !isQuestCopy(scene) || Grasscutter.getGameServer() == null) return;
        if (guideScene(step) != scene.getId()) return;
        Grasscutter.getGameServer()
                .getScheduler()
                .scheduleDelayedTask(
                        () -> {
                            if (player.getScene() != scene
                                    || scene.getHost() != player
                                    || !goesOnElsewhere(
                                            player.getQuestManager().getActiveMainQuests().stream()
                                                    .flatMap(q -> q.getChildQuests().values().stream())
                                                    .toList(),
                                            main.getParentQuestId(),
                                            scene.getId())) return;
                            Grasscutter.getGameServer().getDungeonSystem().exitDungeon(player);
                        },
                        SECONDS_BEFORE_LEAVING);
    }

    private static boolean isQuestCopy(Scene scene) {
        var dungeon = scene.getDungeonManager();
        return dungeon != null
                && dungeon.getDungeonData() != null
                && (dungeon.getDungeonData().getType() == DungeonType.DUNGEON_BIGWORLD_MIRROR
                        || SceneScriptIndex.get().isTalkRoom(scene.getId()));
    }

    /** Whether the quest has running steps, all with a marker elsewhere, and no other needs the scene. */
    static boolean goesOnElsewhere(Collection<GameQuest> steps, int mainQuest, int sceneId) {
        boolean goesOn = false;
        for (var step : steps) {
            if (step.getState() != QuestState.QUEST_STATE_UNFINISHED) continue;
            int guide = guideScene(step);
            if (guide == sceneId) return false;
            if (step.getMainQuestId() != mainQuest) continue;
            if (guide <= 0) return false;
            goesOn = true;
        }
        return goesOn;
    }

    private static int guideScene(GameQuest step) {
        var guide = step.getQuestData() == null ? null : step.getQuestData().getGuide();
        return guide == null ? 0 : guide.getGuideScene();
    }

    /** Called on the quest event thread after the player arrived in their own open world. */
    static void onOpenWorld(QuestManager quests) {
        for (var main : quests.getActiveMainQuests()) {
            var entering = enteringStepToRepeat(main.getChildQuests().values());
            if (entering == null) continue;
            Grasscutter.getLogger()
                    .debug("Quest {} goes back to entering its domain.", entering.getSubQuestId());
            main.rewindTo(entering, true);
        }
    }

    /** The scenes a running step must not leave, but where the player no longer is after a login. */
    static Set<Integer> scenesLeftByLogin(Collection<GameMainQuest> quests, int sceneId) {
        return scenesLeft(
                quests.stream()
                        .filter(main -> main.getChildQuests() != null)
                        .flatMap(main -> main.getChildQuests().values().stream())
                        .toList(),
                sceneId);
    }

    static Set<Integer> scenesLeft(Collection<GameQuest> steps, int sceneId) {
        var scenes = new TreeSet<Integer>();
        for (var step : steps) {
            if (step.getState() != QuestState.QUEST_STATE_UNFINISHED
                    || step.getQuestData() == null
                    || step.getQuestData().getFailCond() == null) continue;
            for (var cond : step.getQuestData().getFailCond())
                if (cond.getType() == QuestContent.QUEST_CONTENT_LEAVE_SCENE
                        && cond.getParam() != null
                        && cond.getParam().length > 0
                        && cond.getParam()[0] > 0
                        && cond.getParam()[0] != sceneId) scenes.add(cond.getParam()[0]);
        }
        return scenes;
    }

    @Nullable static GameQuest enteringStepToRepeat(Collection<GameQuest> steps) {
        var known = steps.stream().filter(step -> step.getQuestData() != null).toList();
        var active =
                known.stream()
                        .filter(step -> step.getState() == QuestState.QUEST_STATE_UNFINISHED)
                        .toList();
        if (active.isEmpty()) return null;
        return known.stream()
                .filter(step -> step.getState() == QuestState.QUEST_STATE_FINISHED)
                .filter(step -> step.getQuestData().isRewind())
                .filter(step -> isLeftTooEarly(step, active, known))
                .max(Comparator.comparingInt(step -> step.getQuestData().getOrder()))
                .orElse(null);
    }

    private static boolean isLeftTooEarly(
            GameQuest entering, Collection<GameQuest> active, Collection<GameQuest> steps) {
        // The first step inside that knows the way back. Once it began, the game data handles it.
        var guarded =
                steps.stream()
                        .filter(step -> rollsBackTo(step.getQuestData(), entering))
                        .min(Comparator.comparingInt(step -> step.getQuestData().getOrder()))
                        .orElse(null);
        if (guarded == null || guarded.getState() != QuestState.QUEST_STATE_UNSTARTED) return false;

        int from = entering.getQuestData().getOrder();
        int to = guarded.getQuestData().getOrder();
        return active.stream().noneMatch(step -> rollsBackTo(step.getQuestData(), entering))
                && active.stream()
                        .map(GameQuest::getQuestData)
                        .anyMatch(
                                data ->
                                        data.getOrder() > from
                                                && data.getOrder() < to
                                                && !isDoneByLeaving(data));
    }

    /** Whether leaving the domain that this step enters fails the other step and leads back. */
    private static boolean rollsBackTo(QuestData step, GameQuest entering) {
        if (step.getFailCond() == null || step.getFailExec() == null) return false;
        String target = String.valueOf(entering.getSubQuestId());
        return step.getFailExec().stream()
                        .anyMatch(
                                exec ->
                                        exec.getType() == QuestExec.QUEST_EXEC_ROLLBACK_QUEST
                                                && exec.getParam() != null
                                                && exec.getParam().length > 0
                                                && target.equals(exec.getParam()[0]))
                && step.getFailCond().stream()
                        .anyMatch(
                                condition ->
                                        condition.getType()
                                                        == QuestContent.QUEST_CONTENT_ENTER_MY_WORLD
                                                || condition.getType()
                                                                == QuestContent
                                                                        .QUEST_CONTENT_FAIL_DUNGEON
                                                        && enters(
                                                                entering.getQuestData(),
                                                                condition.getParam()))
                && enters(entering.getQuestData(), null);
    }

    /** Whether the step is done by entering a domain: the given one, or any for {@code null}. */
    private static boolean enters(QuestData step, @Nullable int[] dungeon) {
        return step.getFinishCond() != null
                && step.getFinishCond().stream()
                        .filter(
                                condition ->
                                        condition.getType()
                                                == QuestContent.QUEST_CONTENT_ENTER_DUNGEON)
                        .map(condition -> condition.getParam())
                        .filter(Objects::nonNull)
                        .anyMatch(
                                param ->
                                        dungeon == null
                                                || dungeon.length > 0
                                                        && param.length > 0
                                                        && param[0] == dungeon[0]);
    }

    private static boolean isDoneByLeaving(QuestData step) {
        return step.getFinishCond() != null
                && step.getFinishCond().stream()
                        .anyMatch(condition -> LEAVING.contains(condition.getType()));
    }
}
