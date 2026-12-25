package emu.grasscutter.game.quest.exec;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.*;
import emu.grasscutter.game.quest.enums.QuestExec;
import emu.grasscutter.game.quest.handlers.QuestExecHandler;

@QuestValueExec(QuestExec.QUEST_EXEC_SET_QUEST_GLOBAL_VAR)
public class ExecSetQuestGlobalVar extends QuestExecHandler {
    @Override
    public boolean execute(
            GameQuest quest, QuestData.QuestExecParam condition, String... paramStr) {
        if (paramStr == null || paramStr.length < 2) return false;
        int[] variables = ExecTargets.parse(paramStr[0]);
        int[] values = ExecTargets.parse(paramStr[1]);
        if (variables.length == 0 || variables.length != values.length) return false;
        for (int i = 0; i < variables.length; i++)
            quest.getOwner().getQuestManager().setQuestGlobalVarValue(variables[i], values[i]);
        return true;
    }
}
