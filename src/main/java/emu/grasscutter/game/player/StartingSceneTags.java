package emu.grasscutter.game.player;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.data.excels.scene.SceneTagData;
import emu.grasscutter.game.quest.enums.*;
import emu.grasscutter.scripts.SceneScriptIndex;
import java.util.*;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;

/**
 * The scene tags every player starts with. They choose which version of a place the client shows;
 * where one is missing, the ground can have a hole. They used to be given to new accounts only, so
 * an existing account never got those of a newer game version.
 *
 * <p>At login an account gets the ones it was never given. The player remembers which those are,
 * because one that is gone was switched off by a quest and has to stay off.
 */
final class StartingSceneTags {
    private StartingSceneTags() {}

    static List<SceneTagData> all() {
        return GameData.getSceneTagDataMap().values().stream()
                .filter(SceneTagData::isDefaultValid)
                .toList();
    }

    /** Gives a new account all of them. */
    static void applyAll(Player player) {
        add(player, all());
        player.setKnownSceneTags(ids(all()));
    }

    /** Gives an existing account those that came with a newer version. */
    static void applyMissing(Player player) {
        var defaults = all();
        if (defaults.isEmpty()) return;
        var known = player.getKnownSceneTags();
        if (known != null && known.containsAll(ids(defaults))) return;

        // An account from before this list: what is missing may also have been switched off.
        IntPredicate switchedOff = known != null ? tag -> false : switchedOffFor(player);
        // "tag unlock all" put every later version in place of the starting ones.
        var missing =
                known == null && hasEveryLaterTag(player)
                        ? List.<SceneTagData>of()
                        : missing(defaults, player.getSceneTags(), known, switchedOff);
        add(player, missing);
        player.setKnownSceneTags(ids(defaults));
        player.save();
        if (!missing.isEmpty())
            Grasscutter.getLogger()
                    .info(
                            "Gave uid {} {} scene tags it never had: {}.",
                            player.getUid(),
                            missing.size(),
                            missing.stream().map(SceneTagData::getId).sorted().toList());
    }

    static List<SceneTagData> missing(
            Collection<SceneTagData> defaults,
            Map<Integer, Set<Integer>> owned,
            Set<Integer> known,
            IntPredicate switchedOff) {
        return defaults.stream()
                .filter(tag -> !owned.getOrDefault(tag.getSceneId(), Set.of()).contains(tag.getId()))
                .filter(tag -> known == null || !known.contains(tag.getId()))
                .filter(tag -> !switchedOff.test(tag.getId()))
                .toList();
    }

    private static boolean hasEveryLaterTag(Player player) {
        var owned = player.getSceneTags().getOrDefault(3, Set.of());
        long later = 0;
        long held = 0;
        for (var tag : GameData.getSceneTagDataMap().values()) {
            if (tag.getSceneId() != 3 || tag.isDefaultValid()) continue;
            later++;
            if (owned.contains(tag.getId())) held++;
        }
        // Not quite all: a newer version has more of them.
        return later > 0 && held * 10 >= later * 8;
    }

    private static Set<Integer> ids(Collection<SceneTagData> tags) {
        return tags.stream().map(SceneTagData::getId).collect(Collectors.toCollection(HashSet::new));
    }

    private static void add(Player player, Collection<SceneTagData> tags) {
        for (var tag : tags)
            player.getSceneTags()
                    .computeIfAbsent(tag.getSceneId(), scene -> new HashSet<>())
                    .add(tag.getId());
    }

    /** What the player's quests, level tags or a script may have switched off so far. */
    private static IntPredicate switchedOffFor(Player player) {
        var off = new HashSet<Integer>(SceneScriptIndex.get().deletedSceneTags());
        for (int level : player.getPlayerProgress().getActiveLevelTagIds()) {
            var data = GameData.getLevelTagDataMap().get(level);
            if (data != null && data.getRemoveSceneTagIdList() != null)
                off.addAll(data.getRemoveSceneTagIdList());
        }
        for (var step : GameData.getQuestDataMap().values()) {
            var deleted = deletedBy(step, stateOf(player, step));
            off.addAll(deleted);
        }
        return off::contains;
    }

    private static QuestState stateOf(Player player, QuestData step) {
        if (player.getForcedFinishedQuests().contains(step.getMainId()))
            return QuestState.QUEST_STATE_FINISHED;
        var main = player.getQuestManager().getMainQuests().get(step.getMainId());
        if (main == null) return QuestState.QUEST_STATE_UNSTARTED;
        var quest = main.getChildQuests() == null ? null : main.getChildQuests().get(step.getSubId());
        if (quest != null && quest.getState() != null) return quest.getState();
        return main.isFinished()
                ? QuestState.QUEST_STATE_FINISHED
                : QuestState.QUEST_STATE_UNSTARTED;
    }

    /** The scene tags the step has switched off by the time it is in this state. */
    static Set<Integer> deletedBy(QuestData step, QuestState state) {
        int value = state.getValue();
        if (value < QuestState.QUEST_STATE_UNFINISHED.getValue()) return Set.of();
        var deleted = new HashSet<Integer>();
        collect(step.getBeginExec(), deleted);
        if (value == QuestState.QUEST_STATE_FINISHED.getValue())
            collect(step.getFinishExec(), deleted);
        if (value == QuestState.QUEST_STATE_FAILED.getValue()) collect(step.getFailExec(), deleted);
        return deleted;
    }

    private static void collect(List<QuestData.QuestExecParam> execs, Set<Integer> deleted) {
        if (execs == null) return;
        for (var exec : execs) {
            if (exec == null
                    || exec.getType() != QuestExec.QUEST_EXEC_DEL_SCENE_TAG
                    || exec.getParam() == null
                    || exec.getParam().length < 2) continue;
            try {
                deleted.add(Integer.parseInt(exec.getParam()[1].trim()));
            } catch (NumberFormatException ignored) {
                // Names no tag.
            }
        }
    }
}
