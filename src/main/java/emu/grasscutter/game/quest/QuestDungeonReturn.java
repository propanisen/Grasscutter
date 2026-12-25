package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.enums.QuestContent;
import emu.grasscutter.game.quest.enums.QuestExec;
import emu.grasscutter.game.quest.enums.QuestState;
import java.util.Collection;
import java.util.Comparator;
import java.util.Objects;
import java.util.Set;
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

    private QuestDungeonReturn() {}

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
