package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.PlayerProperty;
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

    /**
     * Open states the client opens itself while the prologue and its tutorials are played: Paimon,
     * quest navigation (without it no quest can be tracked) and the tutorial hints. They have no
     * condition in the game data. The list is what an account that played the prologue has and a
     * seeded test account lacked (2026-12-11).
     */
    static final int[] PROLOGUE_OPEN_STATES = {
        1, 2, 8, 13, 15, 18, 21, 22, 23, 25, 28, 33, 35, 36, 40, 56, 58, 86, 90, 2103, 2105, 2106,
        4100, 4101, 6322, 6323, 6324
    };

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

    /**
     * What the skipped prologue would have given: the open states above and gliding. Rewards,
     * characters and items of the skipped quests are still missing.
     */
    static void givePrologueBasics(Player player) {
        var progress = player.getProgressManager();
        for (int state : PROLOGUE_OPEN_STATES) {
            if (GameData.getOpenStateDataMap().containsKey(state)
                    && player.getOpenStates().getOrDefault(state, 0) == 0) {
                progress.forceSetOpenState(state, 1);
            }
        }
        player.setProperty(PlayerProperty.PROP_IS_FLYABLE, 1);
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
        if (changed > 0) givePrologueBasics(player);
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
