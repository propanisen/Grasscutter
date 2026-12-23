package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.PersonalLineData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.enums.*;

/**
 * The Story Quests of the characters, which are opened with a Story Key in the quest menu.
 *
 * <p>The game data still holds what each one needs: an Adventure Rank and finished quests. The
 * condition that starts its first step is lost for many, so opening one starts that step directly.
 */
public final class StoryQuestLines {
    public enum State {
        /** The Adventure Rank is too low. */
        LOCKED_LEVEL,
        /** A quest that comes before is missing. */
        LOCKED_QUEST,
        /** Everything is met, a Story Key opens it. */
        CAN_UNLOCK,
        ONGOING,
        FINISHED
    }

    private StoryQuestLines() {}

    public static State stateOf(Player player, PersonalLineData line) {
        var quests = player.getQuestManager();
        if (started(quests, firstMainQuest(line))) {
            var chapter = GameData.getChapterDataMap().get(line.getChapterId());
            return chapter != null && isDone(quests, chapter.getEndQuestId())
                    ? State.FINISHED
                    : State.ONGOING;
        }
        // Paid for already but never begun: nothing can lock it again, and it opens without a key.
        if (player.getPersonalLineList().contains(line.getId())) return State.CAN_UNLOCK;
        if (player.getLevel() < neededLevel(line)) return State.LOCKED_LEVEL;
        return missingQuest(quests, line) != 0 ? State.LOCKED_QUEST : State.CAN_UNLOCK;
    }

    public static int neededLevel(PersonalLineData line) {
        var chapter = GameData.getChapterDataMap().get(line.getChapterId());
        return chapter == null ? 0 : chapter.getNeedPlayerLevel();
    }

    /** The first step that must be finished before and is not, or 0. */
    public static int missingQuest(QuestManager quests, PersonalLineData line) {
        if (line.getPreQuestId() == null) return 0;
        for (int step : line.getPreQuestId()) {
            if (!isDone(quests, step)) return step;
        }
        return 0;
    }

    /** Opens a Story Quest and starts its first step; false if it is still locked or running. */
    public static boolean unlock(Player player, PersonalLineData line) {
        if (stateOf(player, line) != State.CAN_UNLOCK) return false;
        open(player, line);
        return true;
    }

    static void open(Player player, PersonalLineData line) {
        player.addPersonalLine(line.getId());
        start(player, line);
    }

    private static void start(Player player, PersonalLineData line) {
        int main = firstMainQuest(line);
        if (main == 0 || started(player.getQuestManager(), main)) return;
        Grasscutter.getLogger()
                .debug("Starting Story Quest {} (main quest {})", line.getId(), main);
        player.getQuestManager().startMainQuest(main);
    }

    static int firstMainQuest(PersonalLineData line) {
        var step = GameData.getQuestDataMap().get(line.getStartQuestId());
        return step == null ? 0 : step.getMainId();
    }

    static boolean started(QuestManager quests, int mainQuestId) {
        return !QuestManager.canResumeUnlinkedParent(quests.getMainQuestById(mainQuestId));
    }

    /** Whether a step is finished, or its main quest closed at another of its last steps. */
    public static boolean isDone(QuestManager quests, int subQuestId) {
        var step = quests.getQuestById(subQuestId);
        if (step == null) return false;
        if (step.getState() == QuestState.QUEST_STATE_FINISHED) return true;
        if (step.getQuestData() == null || !step.getQuestData().isFinishParent()) return false;
        var main = quests.getMainQuestById(step.getMainQuestId());
        return main != null && main.isFinished();
    }
}
