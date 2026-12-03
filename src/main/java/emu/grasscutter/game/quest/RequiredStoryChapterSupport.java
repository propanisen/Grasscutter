package emu.grasscutter.game.quest;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.ChapterData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.enums.QuestCond;
import emu.grasscutter.game.quest.enums.QuestContent;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.game.quest.enums.QuestType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * Starts a free character Story Quest that the story waits for.
 *
 * <p>Inazuma Act II begins only after the first chapters of Ayaka's and Yoimiya's Story Quests have
 * ended: step 200807 starts when Act I is over and waits for their end quests 1200804 and 1201309.
 * The game hands these two chapters out for free at that point. In the 7.x data, though, the first
 * quest of each chapter waits for "quest 0 is finished", the placeholder left where a prerequisite
 * was lost, and nothing else starts them, so the story stopped after Act I.
 *
 * <p>When a started step waits for the end quest of a Story Quest chapter whose first quest has
 * lost its start condition, this starts the first main quest of that chapter. The rest of the
 * chapter follows through the suggested next main quests, as with other such chains. Chapters that
 * the player unlocks with a Story Key are left to the player.
 */
public final class RequiredStoryChapterSupport {
    private RequiredStoryChapterSupport() {}

    /** Called when a quest step starts. */
    static void onQuestStarted(GameQuest quest) {
        if (quest == null || !QuestManager.isQuestingActive()) return;
        var manager = quest.getOwner().getQuestManager();
        var heads = chapterHeadsFor(quest.getQuestData());
        if (heads.isEmpty()) return;
        // The step is still being set up; start the chapters after it, on the quest thread.
        QuestManager.eventExecutor.submit(() -> startChapters(manager, heads));
    }

    /** Recheck steps that were already waiting, e.g. from before this support existed. */
    static void resumeOnLogin(QuestManager manager) {
        if (manager == null || !QuestManager.isQuestingActive()) return;
        for (var main : new ArrayList<>(manager.getActiveMainQuests())) {
            for (var quest : new ArrayList<>(main.getChildQuests().values())) {
                if (quest.getState() != QuestState.QUEST_STATE_UNFINISHED) continue;
                startChapters(manager, chapterHeadsFor(quest.getQuestData()));
            }
        }
    }

    /** A higher Adventure Rank may let a waiting chapter start. */
    static void onConditionEvent(QuestManager manager, QuestCond type) {
        if (type == QuestCond.QUEST_COND_PLAYER_LEVEL_EQUAL_GREATER) resumeOnLogin(manager);
    }

    private static void startChapters(QuestManager manager, List<Integer> heads) {
        for (int head : heads) {
            if (chainStarted(manager, head)) continue;
            int rank = chapterRank(head);
            if (manager.getPlayer().getLevel() < rank) continue;
            manager.startMainQuestIfUnlinked(head);
        }
    }

    /**
     * The first main quests of the Story Quest chapters that a step waits for, where the chapter
     * cannot start on its own.
     */
    static List<Integer> chapterHeadsFor(QuestData data) {
        var heads = new ArrayList<Integer>();
        if (data == null || data.getFinishCond() == null) return heads;
        for (var cond : data.getFinishCond()) {
            if (cond == null
                    || cond.getType() != QuestContent.QUEST_CONTENT_QUEST_STATE_EQUAL
                    || cond.getParam() == null
                    || cond.getParam().length < 2
                    || cond.getParam()[1] != QuestState.QUEST_STATE_FINISHED.getValue()) continue;
            int head = chapterHead(cond.getParam()[0]);
            if (head > 0 && !heads.contains(head)) heads.add(head);
        }
        return heads;
    }

    /**
     * The first main quest of the free Story Quest chapter that ends with this quest, if that
     * chapter cannot start on its own; 0 otherwise.
     */
    static int chapterHead(int endQuestId) {
        var chapter = ChapterData.getEndQuestChapterMap().get(endQuestId);
        var end = GameData.getQuestDataMap().get(endQuestId);
        if (chapter == null || end == null || needsStoryKey(chapter.getId())) return 0;
        var endMain = GameData.getMainQuestDataMap().get(end.getMainId());
        if (endMain == null || endMain.getType() != QuestType.LQ) return 0;

        int head = end.getMainId();
        var seen = new HashSet<Integer>();
        while (seen.add(head)) {
            int previous = suggestedBy(head);
            if (previous <= 0) break;
            head = previous;
        }
        return QuestManager.opensUnlinked(head) ? head : 0;
    }

    /** The main quest that suggests this one as the next to play, or 0. */
    private static int suggestedBy(int mainQuestId) {
        for (var main : GameData.getMainQuestDataMap().values()) {
            var next = main.getSuggestTrackMainQuestList();
            if (next == null || main.getType() != QuestType.LQ) continue;
            for (int id : next) {
                if (id == mainQuestId) return main.getId();
            }
        }
        return 0;
    }

    private static boolean needsStoryKey(int chapterId) {
        return GameData.getPersonalLineDataMap().values().stream()
                .anyMatch(line -> line.getChapterId() == chapterId);
    }

    /** Whether any main quest of the chain from this head on has been started. */
    private static boolean chainStarted(QuestManager manager, int head) {
        var seen = new HashSet<Integer>();
        var queue = new ArrayList<Integer>(List.of(head));
        while (!queue.isEmpty()) {
            int id = queue.remove(queue.size() - 1);
            if (!seen.add(id)) continue;
            if (manager.getMainQuestById(id) != null) return true;
            var data = GameData.getMainQuestDataMap().get(id);
            if (data != null && data.getSuggestTrackMainQuestList() != null) {
                for (int next : data.getSuggestTrackMainQuestList()) queue.add(next);
            }
        }
        return false;
    }

    /** The Adventure Rank that the chapter of this chain asks for, or 0. */
    private static int chapterRank(int head) {
        var seen = new HashSet<Integer>();
        int id = head;
        while (id > 0 && seen.add(id)) {
            var data = GameData.getMainQuestDataMap().get(id);
            if (data == null) break;
            for (var chapter : ChapterData.getEndQuestChapterMap().values()) {
                var end = GameData.getQuestDataMap().get(chapter.getEndQuestId());
                if (end != null && end.getMainId() == id) return chapter.getNeedPlayerLevel();
            }
            var next = data.getSuggestTrackMainQuestList();
            id = next != null && next.length > 0 ? next[0] : 0;
        }
        return 0;
    }
}
