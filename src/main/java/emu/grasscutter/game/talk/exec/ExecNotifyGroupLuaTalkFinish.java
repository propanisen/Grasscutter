package emu.grasscutter.game.talk.exec;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.TalkConfigData;
import emu.grasscutter.data.excels.TalkConfigData.TalkExecParam;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.GameQuest;
import emu.grasscutter.game.quest.enums.*;
import emu.grasscutter.game.talk.*;
import emu.grasscutter.scripts.SceneScriptIndex;
import java.util.*;
import java.util.stream.IntStream;

/**
 * Tells the script of a group that the talk is over. The scripts these talks name only place
 * things in the resources, so nobody would answer: quest steps that wait for their notify, such as
 * 7716001 for "Q7710118", waited forever. The server sends that notify in their place.
 */
@TalkValueExec(TalkExec.TALK_EXEC_NOTIFY_GROUP_LUA_TALK_FINISH)
public final class ExecNotifyGroupLuaTalkFinish extends TalkExecHandler {
    @Override
    public void execute(Player player, TalkConfigData talkData, TalkExecParam execParam) {
        var index = SceneScriptIndex.get();
        if (!groups(execParam).allMatch(index::isSilent)) return;
        for (int step : stepsOf(talkData)) {
            var quest = player.getQuestManager().getQuestById(step);
            if (quest == null || quest.getState() != QuestState.QUEST_STATE_UNFINISHED) continue;
            if (!allHeard(quest, talkData.getId(), GameData.getTalkConfigDataMap().values()))
                continue;
            for (var name : missingNotifies(quest.getQuestData(), index)) {
                Grasscutter.getLogger()
                        .debug("Talk {} sends the missing notify {}.", talkData.getId(), name);
                player.getPlayerProgress().addToCurrentProgress(name, 1);
                player.getQuestManager().queueEvent(QuestCond.QUEST_COND_LUA_NOTIFY, name, 0);
                player.getQuestManager().queueEvent(QuestContent.QUEST_CONTENT_LUA_NOTIFY, name, 0);
            }
        }
    }

    private static IntStream groups(TalkExecParam exec) {
        var param = exec.getParam();
        if (param == null || param.length == 0) return IntStream.empty();
        return Arrays.stream(param[0].split(","))
                .map(String::trim)
                .filter(group -> group.matches("\\d{9}"))
                .mapToInt(Integer::parseInt);
    }

    /**
     * The steps a talk may belong to: those it begins in, and the one with its own id. Talk 7715801
     * begins once 7711202 is over, while step 7715801 waits.
     */
    static Set<Integer> stepsOf(TalkConfigData talk) {
        var steps = new LinkedHashSet<>(talk.getSteps());
        steps.add(talk.getId());
        return steps;
    }

    /** A step with several such talks (7523205 has three) is over after the last of them. */
    static boolean allHeard(GameQuest quest, int talkId, Collection<TalkConfigData> talks) {
        var heard = quest.getMainQuest().getTalks();
        return talks.stream()
                .filter(talk -> talk.getId() != talkId && notifiesGroup(talk))
                .filter(talk -> stepsOf(talk).contains(quest.getSubQuestId()))
                .allMatch(talk -> heard.containsKey(talk.getId()));
    }

    private static boolean notifiesGroup(TalkConfigData talk) {
        return talk.getFinishExec() != null
                && talk.getFinishExec().stream()
                        .anyMatch(exec ->
                                exec.getType()
                                        == TalkExec.TALK_EXEC_NOTIFY_GROUP_LUA_TALK_FINISH);
    }

    /** The steps that such a talk ends. */
    public static Set<Integer> answeredSteps(Collection<TalkConfigData> talks) {
        var steps = new HashSet<Integer>();
        for (var talk : talks) if (notifiesGroup(talk)) steps.addAll(stepsOf(talk));
        return steps;
    }

    /** The notifies the step waits for that no script sends. */
    public static List<String> missingNotifies(QuestData step, SceneScriptIndex index) {
        if (step == null || step.getFinishCond() == null) return List.of();
        return step.getFinishCond().stream()
                .filter(cond -> cond.getType() == QuestContent.QUEST_CONTENT_LUA_NOTIFY)
                .map(QuestData.QuestContentCondition::getParamStr)
                .filter(name -> name != null && !name.isBlank())
                .filter(name -> Boolean.FALSE.equals(index.mentions(name)))
                .toList();
    }
}
