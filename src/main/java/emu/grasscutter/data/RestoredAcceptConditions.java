package emu.grasscutter.data;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.data.excels.quest.QuestData.QuestAcceptCondition;
import emu.grasscutter.game.quest.WorldQuestStarts;
import emu.grasscutter.game.quest.enums.LogicType;
import emu.grasscutter.game.quest.enums.QuestCond;
import emu.grasscutter.utils.FileUtils;
import emu.grasscutter.utils.JsonUtils;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Puts back start conditions of quest steps that were lost in the 7.x data.
 *
 * <p>In the 7.x data many steps in the middle of a quest start when "quest 0 is finished", the
 * placeholder left where a prerequisite was lost; such a step never starts and its quest stops
 * there. Ayaka's Story Quest stopped this way after "Go to the scene of the incident", and Inazuma
 * Act II waits for it.
 *
 * <p>{@code /quests/restored_accept_conditions.json} holds the conditions of these steps from the
 * game 3.7 data, where they were still intact. It lists only steps that wait for quest 0 in 7.2,
 * that existed in the same main quest in 3.7, whose 3.7 condition names steps that still exist and,
 * in the same main quest, come earlier, and whose condition types the server knows.
 *
 * <p>{@code /quests/restored_accept_conditions_5_0.json} does the same from the game 5.0 data,
 * which still had many conditions lost by 7.2: steps that wait for quest 0 in 7.2 and that the 3.7
 * table does not cover, that existed in the same main quest in 5.0 with a real condition, whose
 * condition types the server knows and whose named steps still exist. Among them are the openings
 * of the Serenitea Pot and of the Chasm quests that Interlude Act III waits for, and most of the
 * Archon Quests from Sumeru on. Step 300012, the opening of Sumeru, is newer than 5.0: it was put
 * in front of 300011 and takes over the condition 300011 had in 5.0.
 *
 * <p>{@code /quests/restored_accept_conditions_6_5.json} adds the steps that the quest table of the
 * "6.5.0 GC" resource pack (guyuqaq/LunaGC-Resources) still has with a real condition and that the
 * other two tables do not cover, under the same rules as the 5.0 table. Every entry of it turned
 * out to be the filler {@code QUEST_COND_UNKNOWN [0, 0]}, as are part of the 5.0 table and of the
 * 6.5 talk table; {@link #names} skips those, so the steps keep their 7.2 condition.
 *
 * <p>{@code /quests/order_gap_derived.json} is applied last and is derived, not taken from game
 * data. Where the 7.2 data leaves out steps in the middle of a quest, the step after the gap waits
 * for quest 0, while every other step waits for the one before it in order. The table makes the
 * step after the gap wait for the step before the gap, so the quest goes on: Fontaine Act I stopped
 * after step 400428 this way. Steps numbered from 99 on, which follow a separate branch, are left
 * out. Whether the game plays these steps in this order is not yet tested.
 *
 * <p>{@link PlaceholderOrderChain} runs after all tables and chains the steps of quests that still
 * wait for quest 0 in every step (the quests new in 7.2 and 7.3) by their order.
 *
 * <p>The 3.7 table is applied first. A condition is replaced only while it is still the quest 0
 * placeholder, so newer data that fixes a step wins.
 */
public final class RestoredAcceptConditions {
    static final String RESOURCE = "/quests/restored_accept_conditions.json";
    static final String RESOURCE_5_0 = "/quests/restored_accept_conditions_5_0.json";
    static final String RESOURCE_6_5 = "/quests/restored_accept_conditions_6_5.json";
    static final String DEAD_STEP_BYPASS = "/quests/dead_step_bypass_5_0.json";
    static final String TALK_DEADLOCK = "/quests/talk_deadlock_6_5.json";
    static final String TALK_DEADLOCK_DERIVED = "/quests/talk_deadlock_derived.json";
    static final String STATE_DEADLOCK_DERIVED = "/quests/state_deadlock_derived.json";
    static final String ROLLBACK_BRANCH_DERIVED = "/quests/rollback_branch_derived.json";
    static final String ORDER_CHAIN_3_7 = "/quests/order_chain_3_7.json";
    static final String SIDE_STEPS_DERIVED = "/quests/side_steps_derived.json";
    static final String ORDER_GAP_DERIVED = "/quests/order_gap_derived.json";
    static final String STORY_QUEST_BRANCHES = "/quests/story_quest_branches_derived.json";
    static final String STORY_QUESTS = "/quests/story_quest_accept_conditions.json";
    static final String HANGOUTS = "/quests/hangout_accept_conditions.json";

    /**
     * "Exploding Population" with its 3.7 start conditions, the same as in the 5.0 data. An
     * ornamental fish caught at the first spot leads straight to the end, and the 7.x data puts that
     * branch into the main chain, where the quest cannot go on.
     */
    static final String FISHING_QUEST = "/quests/fishing_quest_accept_conditions.json";

    /**
     * In the resource pack: the steps of the quests new in 7.x, whose data has no start conditions at
     * all, with them and with the actions the steps begin with. {@link PlaceholderOrderChain} only
     * guessed them by the steps' order, which ran into the branches for players who come back.
     */
    static final String NEW_QUESTS = "Server/new_quest_steps.json";

    private RestoredAcceptConditions() {}

    /** Applies the table to the loaded quest data; returns how many steps were restored. */
    public static int apply() {
        return apply(read(RESOURCE))
                + apply(read(RESOURCE_5_0))
                + apply(read(RESOURCE_6_5))
                + applyBypass(read(DEAD_STEP_BYPASS))
                + applyBypass(read(TALK_DEADLOCK))
                + applyBypass(read(TALK_DEADLOCK_DERIVED))
                + applyBypass(read(STATE_DEADLOCK_DERIVED))
                + applyBypass(read(ROLLBACK_BRANCH_DERIVED))
                + applyBypass(read(ORDER_CHAIN_3_7))
                + applyBypass(read(SIDE_STEPS_DERIVED))
                + applyBypass(read(STORY_QUEST_BRANCHES))
                + apply(read(ORDER_GAP_DERIVED))
                + PlaceholderOrderChain.apply()
                + replace(read(STORY_QUESTS))
                + replace(read(HANGOUTS))
                + replace(read(FISHING_QUEST))
                + replace(readPack(NEW_QUESTS, Entry.class))
                + worldQuestStarts(FileUtils.getResourcePath(WorldQuestStarts.FILE));
    }

    /** World quests that never started; see {@link WorldQuestStarts}. */
    static int worldQuestStarts(Path file) {
        List<Entry> entries = List.of();
        if (Files.isRegularFile(file)) {
            try (var in = Files.newBufferedReader(file)) {
                entries = JsonUtils.loadToList(in, Entry.class);
            } catch (Exception e) {
                Grasscutter.getLogger().error("Could not read the world quest starts in " + file, e);
            }
        } else {
            Grasscutter.getLogger()
                    .warn("{} is missing: update the resource pack for more world quests.", file);
        }
        var starts = new ArrayList<WorldQuestStarts.Start>();
        for (var entry : entries) {
            if (!names(entry) || !entry.start) continue;
            starts.add(
                    new WorldQuestStarts.Start(
                            entry.subId,
                            entry.acceptCond.stream()
                                    .filter(c -> c.getType() == QuestCond.QUEST_COND_STATE_EQUAL)
                                    .map(QuestAcceptCondition::getParam)
                                    .filter(p -> p != null && p.length > 1)
                                    .toList()));
        }
        WorldQuestStarts.set(starts);
        return replace(entries);
    }

    /**
     * The 7.2 data starts most steps when the step before them in the list is finished. Where that
     * step is one the game no longer uses, the chain stops there for good: in the 5.0 data such a
     * step waits for quest 99902, which never starts, and has nothing to finish it. Kokomi's Story
     * Quest waits behind 1202110 that way, the Chasm behind 7104401 to 7104404. The table gives the
     * steps after them their 5.0 start condition back and keeps the unused steps from starting, as
     * in the 5.0 data. A step is only changed while it still waits for exactly the step named.
     *
     * <p>{@code /quests/talk_deadlock_6_5.json} uses the same rule for another kind of stop. Some
     * steps finish on a talk that the client only offers while a later step runs, and in the 7.2
     * data that later step only starts once the first one is finished. In "Kaeya's Problem", step
     * 46103 finishes on talk 46104, which needs step 46104 running, and 46104 waited for 46103. In
     * the 6.5 data these steps start together. For every main quest with such a stop, the table
     * gives each step that waits for the step before it its 6.5 start condition back where that
     * differs, the condition types are known and the steps it names exist.
     *
     * <p>{@code /quests/talk_deadlock_derived.json} covers the stops of this kind that the 6.5 data
     * cannot fix, mostly newer world quests and commissions. It is derived, not taken from game
     * data: a step whose talk the client only offers while the step runs, and that talk is needed
     * by, or only offered before the end of, an earlier step, starts as soon as that earlier step
     * runs. Where the 6.5 data has such steps, they start together with the earlier step too.
     * Step 602633 is left out: it fails on talk 602617, which finishes the step it would start
     * with, so it was rewound at once and Nod-Krai Act V stopped there.
     *
     * <p>{@code /quests/state_deadlock_derived.json} is derived the same way for steps that finish
     * when a later step of the same quest runs, while that later step only starts once the first
     * one is finished. Neither can ever move: "Inversion of Genesis" stopped at its first step
     * 302921, which waits for 302901 to run. The later step starts as soon as the first one runs.
     * The same holds when the later step is reached through a chain of steps that each wait for the
     * one before, back to a step that waits for the first one to finish: "The Kabukimono's Finale"
     * stopped at 303125, which finishes with 303103, behind 303102, 303123 and 303124, and 303102
     * waited for 303125 to finish; Fontaine stopped at 400518 the same way. There the first step of
     * the chain starts as soon as the waiting step runs. A chain of one step counts too: 400517
     * finishes with 400503, which waited for 400517 to finish. Only steps that cannot finish any
     * other way are listed. Steps the 6.5 table already covers with a real condition are left out.
     *
     * <p>{@code /quests/rollback_branch_derived.json} (made by {@code
     * tools/rollback-branch-derive.py}) takes retry branches out of the main chain. A step that
     * rolls its quest back when it finishes is played when the step before it fails, and in the
     * 3.7 data the step after it never waits for it. The 7.2 data chains it like any other step,
     * so the quest went back each time it got there: Snezhnaya Act I looped at 701139. Where the
     * 3.7 data has both steps with conditions the server knows, those are used; otherwise the next
     * step waits for the step before the branch to finish, and the branch for it to fail.
     *
     * <p>{@code /quests/order_chain_3_7.json} gives single steps their 3.7 start condition back
     * where the 7.2 data chained them to the step before, while the game starts them together with
     * it. "Collector of Anemo Sigils": Paimon's remark at Marjorie's shop (2050402, enter region
     * 324) waited for the first talk with Marjorie, so it came after the talk or not at all; in
     * the 3.7 data both steps start once the quest is open. About 4500 steps differ like this; only
     * steps checked in the game are listed.
     *
     * <p>{@code /quests/side_steps_derived.json} is derived for quests whose hidden side steps the
     * 7.3 data orders in front of the first visible step. In "The Night the Moon Returns Home"
     * (Nod-Krai Act VI) 602701 waited for the last of 23 hidden steps, while every talk that moves
     * those steps is only offered while the visible step 602703 runs: the quest never showed and
     * stopped at 602731. The visible steps now start in order from the quest's opening step, and
     * the hidden steps start together once 602703 runs. 602704 starts with 602703 too: the talk
     * that finishes 602703 is only offered while 602704 runs.
     *
     * <p>{@code /quests/story_quest_branches_derived.json} is derived for character Story Quests
     * newer than any data with real conditions. The 7.3 data puts their parallel steps in a row
     * that can never be walked, because a step ends when a later one ends (14044, 16002). An entry
     * can also set how the finish conditions are combined.
     */
    static int applyBypass(List<Entry> entries) {
        int replaced = 0;
        if (entries == null) return 0;
        for (var entry : entries) {
            if (!names(entry)) continue;
            QuestData quest = GameData.getQuestDataMap().get(entry.subId);
            if (quest == null
                    || entry.after <= 0
                    || !quest.replaceOrderCondition(
                            entry.after, entry.acceptCond, entry.acceptCondComb)) continue;
            if (entry.finishCondComb != null) quest.setFinishCondComb(entry.finishCondComb);
            replaced++;
        }
        Grasscutter.getLogger().debug("Bypassed unused steps for {} quest steps.", replaced);
        return replaced;
    }

    /**
     * Hangout Events ({@code tools/hangout-derive.py}): their steps branch, but the 7.x data chains
     * them in list order or lost the condition. The table holds every changed step of the 19
     * chapters and wins over everything applied before it. For 14 chapters the conditions come from
     * older game data; for Kaeya, Layla, Faruzan, Kaveh and Lynette they are derived from the
     * story flow.
     *
     * <p>{@code /quests/story_quest_accept_conditions.json} ({@code
     * tools/story-quest-conditions.py}) does the same for the Story Quests opened with a Story Key,
     * from the 5.0 and 3.7 data. Klee's first visible step waited for an unused hidden one, so the
     * quest showed no goal and no marker.
     */
    static int replace(List<Entry> entries) {
        int replaced = 0;
        if (entries == null) return 0;
        for (var entry : entries) {
            if (!names(entry)) continue;
            QuestData quest = GameData.getQuestDataMap().get(entry.subId);
            if (quest == null) continue;
            quest.replaceAcceptConditions(entry.acceptCond, entry.acceptCondComb);
            if (entry.finishCondComb != null) quest.setFinishCondComb(entry.finishCondComb);
            if (entry.failCondComb != null) quest.setFailCondComb(entry.failCondComb);
            replaced++;
        }
        Grasscutter.getLogger().debug("Set the start conditions of {} hangout and Story Quest steps.", replaced);
        return replaced;
    }

    /** An older resource pack does not have the file. */
    static <T> List<T> readPack(String name, Class<T> type) {
        var file = FileUtils.getResourcePath(name);
        if (!Files.isRegularFile(file)) return List.of();
        try (var in = Files.newBufferedReader(file)) {
            return JsonUtils.loadToList(in, type);
        } catch (Exception e) {
            Grasscutter.getLogger().error("Could not read " + file, e);
            return List.of();
        }
    }

    static List<Entry> read(String resource) {
        try {
            var raw = new String(FileUtils.readResource(resource), StandardCharsets.UTF_8);
            return JsonUtils.loadToList(new StringReader(raw), Entry.class);
        } catch (Exception e) {
            Grasscutter.getLogger()
                    .error("Could not read the restored quest start conditions in " + resource, e);
            return List.of();
        }
    }

    static int apply(List<Entry> entries) {
        int restored = 0;
        if (entries == null) return 0;
        for (var entry : entries) {
            if (!names(entry)) continue;
            QuestData quest = GameData.getQuestDataMap().get(entry.subId);
            if (quest != null
                    && quest.restoreAcceptConditions(entry.acceptCond, entry.acceptCondComb))
                restored++;
        }
        Grasscutter.getLogger().debug("Restored the start conditions of {} quest steps.", restored);
        return restored;
    }

    /**
     * Whether the entry names a real condition. Where the 5.0 and 6.5 data could not name one, it
     * holds {@code QUEST_COND_UNKNOWN [0, 0]}, also in place of finish conditions; that is a
     * filler, not a condition, and nothing can ever fulfil it. Such entries are skipped and the
     * step keeps its 7.2 condition: Caribert stopped after its first step.
     */
    static boolean names(Entry entry) {
        if (entry == null || entry.acceptCond == null || entry.acceptCond.isEmpty()) return false;
        for (var cond : entry.acceptCond) {
            if (cond == null
                    || cond.getType() == null
                    || cond.getType() == QuestCond.QUEST_COND_UNKNOWN
                    || cond.getType() == QuestCond.QUEST_COND_NONE) return false;
        }
        return true;
    }

    static final class Entry {
        int subId;

        /** World quests only: this step opens its quest. */
        boolean start;

        /** Bypass table only: the unused step the 7.2 data makes this one wait for. */
        int after;

        LogicType acceptCondComb;

        /** Story Quests only: how the finish and fail conditions are combined. */
        LogicType finishCondComb;

        LogicType failCondComb;

        List<QuestAcceptCondition> acceptCond;
    }
}
