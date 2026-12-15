package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.ChapterData;
import emu.grasscutter.game.quest.enums.*;
import emu.grasscutter.utils.JsonUtils;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.IntPredicate;

/**
 * Starts Archon Quest acts whose first step lost its start condition.
 *
 * <p>From Sumeru Act VI on, the first step of each act waits for "quest 0 is finished", the
 * placeholder left where a prerequisite was lost, so the story stopped after Act V. The unlock
 * rules are public: the game's notices and guides name the act that must be finished first and the
 * Adventure Rank. {@code /quests/archon_act_starts.json} lists them with their source; the rank
 * also matches {@code needPlayerLevel} of the chapter in the game data. When every listed chapter
 * is finished and the rank is reached, the act's first main quest starts.
 */
public final class ArchonActStartSupport {
    static final String RESOURCE = "/quests/archon_act_starts.json";

    /** One act: its chapter, first main quest, Adventure Rank and the chapters it comes after. */
    static final class Rule {
        int chapter;
        int head;
        int rank;
        int[] after;
        String name;
        String source;
    }

    private static volatile List<Rule> rules;

    private ArchonActStartSupport() {}

    static List<Rule> rules() {
        var loaded = rules;
        if (loaded == null) {
            loaded = read();
            rules = loaded;
        }
        return loaded;
    }

    static List<Rule> read() {
        try (var in = ArchonActStartSupport.class.getResourceAsStream(RESOURCE)) {
            if (in == null) return List.of();
            var list =
                    JsonUtils.loadToList(
                            new InputStreamReader(in, StandardCharsets.UTF_8), Rule.class);
            return list == null ? List.of() : List.copyOf(list);
        } catch (IOException | RuntimeException e) {
            Grasscutter.getLogger().warn("Cannot read {}: {}", RESOURCE, e.toString());
            return List.of();
        }
    }

    /** A finished step may end a chapter that an act waits for. */
    static void onQuestFinished(GameQuest quest) {
        if (quest == null || !QuestManager.isQuestingActive()) return;
        if (!ChapterData.getEndQuestChapterMap().containsKey(quest.getSubQuestId())) return;
        var manager = quest.getOwner().getQuestManager();
        QuestManager.eventExecutor.submit(() -> check(manager));
    }

    /** A higher Adventure Rank may let a waiting act start. */
    static void onConditionEvent(QuestManager manager, QuestCond type) {
        if (type == QuestCond.QUEST_COND_PLAYER_LEVEL_EQUAL_GREATER) check(manager);
    }

    /** Acts that could have started while the player was away, or before this support existed. */
    static void resumeOnLogin(QuestManager manager) {
        check(manager);
    }

    static void check(QuestManager manager) {
        if (manager == null || !QuestManager.isQuestingActive()) return;
        var heads =
                headsToStart(
                        rules(),
                        chapter -> chapterFinished(manager, chapter),
                        manager.getPlayer().getLevel(),
                        head ->
                                !QuestManager.canResumeUnlinkedParent(
                                        manager.getMainQuestById(head)));
        for (int head : heads) {
            Grasscutter.getLogger()
                    .info("Archon act start: uid={} main={}", manager.getPlayer().getUid(), head);
            manager.startMainQuestIfUnlinked(head);
        }
    }

    /** The first main quests of the acts whose chapters before them are finished. */
    static List<Integer> headsToStart(
            List<Rule> rules, IntPredicate chapterFinished, int level, IntPredicate headStarted) {
        var heads = new ArrayList<Integer>();
        for (var rule : rules) {
            if (rule == null || rule.head <= 0 || level < rule.rank) continue;
            if (headStarted.test(rule.head) || chapterFinished.test(rule.chapter)) continue;
            boolean ready = rule.after != null;
            if (ready) {
                for (int chapter : rule.after) {
                    if (!chapterFinished.test(chapter)) {
                        ready = false;
                        break;
                    }
                }
            }
            if (ready) heads.add(rule.head);
        }
        return heads;
    }

    /** Whether the chapter's last step is finished. */
    static boolean chapterFinished(QuestManager manager, int chapterId) {
        var chapter = GameData.getChapterDataMap().get(chapterId);
        if (chapter == null || chapter.getEndQuestId() <= 0) return false;
        var step = manager.getQuestById(chapter.getEndQuestId());
        if (step != null) return step.getState() == QuestState.QUEST_STATE_FINISHED;
        var end = GameData.getQuestDataMap().get(chapter.getEndQuestId());
        var main = end != null ? manager.getMainQuestById(end.getMainId()) : null;
        return main != null
                && (main.isFinished()
                        || main.getState() == ParentQuestState.PARENT_QUEST_STATE_FINISHED);
    }
}
