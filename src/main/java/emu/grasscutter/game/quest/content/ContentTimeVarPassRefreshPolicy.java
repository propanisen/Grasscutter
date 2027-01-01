package emu.grasscutter.game.quest.content;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.*;
import emu.grasscutter.game.quest.enums.QuestContent;
import emu.grasscutter.utils.*;
import java.util.Set;

/**
 * A step that waits in real time: for the next week, the next day or a number of seconds. The step
 * starts when its time variable is set, so its own start is the time to count from.
 */
@QuestValueContent(QuestContent.QUEST_CONTENT_TIME_VAR_PASS_REFRESH_POLICY)
public class ContentTimeVarPassRefreshPolicy extends BaseContent {
    /** The weekly quests of Nod-Krai and Snezhnaya. The resource pack has no row for these. */
    private static final Set<Integer> WEEKLY = Set.of(200005, 200006, 990170);

    @Override
    public boolean execute(
            GameQuest quest,
            QuestData.QuestContentCondition condition,
            String paramStr,
            int... params) {
        int policy;
        try {
            policy = Integer.parseInt(condition.getParamStr());
        } catch (NumberFormatException exception) {
            return false;
        }
        var row = GameData.getRefreshPolicyExcelConfigDataMap().get(policy);
        return hasPassed(
                policy,
                row != null && row.getType() != null && row.getType().name().equals("REFRESH_INTERVAL")
                        ? row.getTime()
                        : null,
                quest.getAcceptTime(),
                Utils.getCurrentSeconds());
    }

    static boolean hasPassed(int policy, String seconds, long since, long now) {
        if (since <= 0) return true;
        if (seconds != null) return now - since >= Long.parseLong(seconds);
        return WEEKLY.contains(policy)
                ? GameDay.crossedWeeklyReset(since, now)
                : GameDay.date(now).isAfter(GameDay.date(since));
    }
}
