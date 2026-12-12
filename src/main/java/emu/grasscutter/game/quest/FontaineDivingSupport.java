package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.enums.QuestContent;
import java.util.*;

/**
 * Starts the hidden world quest 74668 that unlocks diving in Fontaine.
 *
 * <p>Its first step, 7466802, finishes once the player has unlocked one of the Statues of The Seven
 * in Fontaine (scene 3, points 770, 771, 772, 814, 815, 922, 923, 1121). Its second step plays a
 * talk and sets the player able to dive, and Fontaine Act II waits for it (400223 "Find a way to
 * get underwater"). The start condition of 7466802 is the "quest 0" placeholder in every data
 * source, so it never started on its own.
 *
 * <p>Public guides for 4.0 say diving unlocks when the player attunes to any Statue of The Seven in
 * Fontaine, with no quest needed (Sportskeeda and Twinfinite diving guides). So the quest starts as
 * soon as one of the statues its first step names is unlocked, also for players who unlocked one
 * before this rule existed.
 */
public final class FontaineDivingSupport {
    static final int MAIN_QUEST = 74668;
    static final int FIRST_STEP = 7466802;

    private FontaineDivingSupport() {}

    static void resumeOnLogin(QuestManager manager) {
        check(manager);
    }

    /** Called after the player unlocked a teleport point or statue. */
    public static void onTransPointUnlocked(QuestManager manager) {
        if (manager == null || !QuestManager.isQuestingActive()) return;
        QuestManager.eventExecutor.submit(() -> check(manager));
    }

    static void check(QuestManager manager) {
        if (manager == null || !QuestManager.isQuestingActive()) return;
        if (!manager.canStartMainQuestIfUnlinked(MAIN_QUEST)) return;
        var statues = statues(GameData.getQuestDataMap().get(FIRST_STEP));
        if (!anyUnlocked(statues, manager.getPlayer().getUnlockedScenePoints())) return;
        Grasscutter.getLogger()
                .info(
                        "Fontaine diving quest start: uid={} main={}",
                        manager.getPlayer().getUid(),
                        MAIN_QUEST);
        manager.startMainQuestIfUnlinked(MAIN_QUEST);
    }

    /** The points the step's finish conditions name, per scene. */
    static Map<Integer, Set<Integer>> statues(QuestData step) {
        var points = new HashMap<Integer, Set<Integer>>();
        if (step == null || step.getFinishCond() == null) return points;
        for (var cond : step.getFinishCond()) {
            if (cond == null || cond.getParam() == null || cond.getParam().length < 2) continue;
            int scene = cond.getParam()[0];
            if (scene <= 0) continue;
            if (cond.getType() == QuestContent.QUEST_CONTENT_UNLOCK_TRANS_POINT) {
                if (cond.getParam()[1] > 0)
                    points.computeIfAbsent(scene, k -> new HashSet<>()).add(cond.getParam()[1]);
            } else if (cond.getType() == QuestContent.QUEST_CONTENT_UNLOCK_ANY_TRANS_POINT) {
                for (var part : String.valueOf(cond.getParamStr()).split("[^0-9]+")) {
                    if (part.isEmpty()) continue;
                    int point = Integer.parseInt(part);
                    if (point > 0) points.computeIfAbsent(scene, k -> new HashSet<>()).add(point);
                }
            }
        }
        return points;
    }

    static boolean anyUnlocked(
            Map<Integer, Set<Integer>> statues,
            Map<Integer, ? extends Collection<Integer>> unlocked) {
        if (unlocked == null) return false;
        for (var entry : statues.entrySet()) {
            var have = unlocked.get(entry.getKey());
            if (have == null) continue;
            for (int point : entry.getValue()) if (have.contains(point)) return true;
        }
        return false;
    }
}
