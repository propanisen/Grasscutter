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

    /** Chapter ids from a list such as {@code 1001-1306,2031}. */
    public static Set<Integer> parseChapters(String spec) {
        var chapters = new TreeSet<Integer>();
        if (spec == null || spec.isBlank()) return chapters;
        for (var part : spec.split(",")) {
            part = part.trim();
            if (part.isEmpty()) continue;
            int dash = part.indexOf('-');
            if (dash < 0) {
                chapters.add(Integer.parseInt(part));
                continue;
            }
            int first = Integer.parseInt(part.substring(0, dash).trim());
            int last = Integer.parseInt(part.substring(dash + 1).trim());
            if (last - first > 10_000) throw new NumberFormatException("range too long: " + part);
            for (int id = first; id <= last; id++) chapters.add(id);
        }
        return chapters;
    }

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
        // An act whose chapters before it are finished now can start.
        ArchonActStartSupport.check(manager);
        Grasscutter.getLogger()
                .info(
                        "Story seed: uid={} chapters={} main quests finished={}",
                        player.getUid(),
                        chapterIds,
                        changed);
        return changed;
    }
}
