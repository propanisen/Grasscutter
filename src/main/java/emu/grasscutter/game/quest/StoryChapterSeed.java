package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.utils.*;
import java.io.IOException;
import java.util.*;

/**
 * Puts a player at a later point of the story: every main quest of the given chapters is marked
 * finished, as if it was played long ago.
 *
 * <p>Only the player's saved quest state changes; the game data is read, never written. No quest
 * actions run and no rewards are given, so map unlocks, items and characters the skipped quests
 * hand out are missing. Meant for tests and test accounts, never for a player's own account.
 */
public final class StoryChapterSeed {
    /** One row of MainQuestExcelConfigData: the main quest and the chapter it belongs to. */
    static final class MainQuestChapter {
        int id;
        int chapterId;
    }

    private StoryChapterSeed() {}

    /** The main quests of each chapter, from MainQuestExcelConfigData. */
    static Map<Integer, List<Integer>> mainQuestsByChapter() throws IOException {
        var rows =
                JsonUtils.loadToList(
                        FileUtils.getExcelPath("MainQuestExcelConfigData.json"),
                        MainQuestChapter.class);
        var byChapter = new TreeMap<Integer, List<Integer>>();
        if (rows == null) return byChapter;
        for (var row : rows) {
            if (row == null || row.chapterId <= 0) continue;
            byChapter.computeIfAbsent(row.chapterId, c -> new ArrayList<>()).add(row.id);
        }
        byChapter.values().forEach(Collections::sort);
        return byChapter;
    }

    /** Marks the main quests of these chapters finished. Returns how many main quests changed. */
    public static int finishChapters(Player player, Collection<Integer> chapterIds)
            throws IOException {
        var byChapter = mainQuestsByChapter();
        var manager = player.getQuestManager();
        int time = Utils.getCurrentSeconds();
        int changed = 0;
        for (int chapter : new TreeSet<>(chapterIds)) {
            for (int mainId : byChapter.getOrDefault(chapter, List.of())) {
                if (GameData.getMainQuestDataMap().get(mainId) == null) continue;
                var main = manager.getMainQuestById(mainId);
                if (main == null) {
                    main = new GameMainQuest(player, mainId);
                    manager.getMainQuests().put(mainId, main);
                } else if (main.isFinished()) {
                    continue;
                }
                main.markFinishedQuietly(time);
                main.save();
                changed++;
            }
        }
        Grasscutter.getLogger()
                .info(
                        "Story seed: uid={} chapters={} main quests finished={}",
                        player.getUid(),
                        chapterIds,
                        changed);
        return changed;
    }
}
