package emu.grasscutter.game.quest.exec;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.*;
import emu.grasscutter.game.quest.enums.QuestExec;
import emu.grasscutter.game.quest.handlers.QuestExecHandler;

@QuestValueExec(QuestExec.QUEST_EXEC_REGISTER_DYNAMIC_GROUP)
public class ExecRegisterDynamicGroup extends QuestExecHandler {

    @Override
    public boolean execute(
            GameQuest quest, QuestData.QuestExecParam condition, String... paramStr) {
        if (paramStr == null || paramStr.length < 2) return false;
        // Several groups come with one scene each.
        int[] sceneIds = ExecTargets.parse(paramStr[0]);
        int[] groupIds = ExecTargets.parse(paramStr[1]);
        if (sceneIds.length == 0 || groupIds.length == 0) return false;
        boolean registered = true;
        for (int i = 0; i < groupIds.length; i++) {
            int sceneId = sceneIds[Math.min(i, sceneIds.length - 1)];
            registered &= register(quest, sceneId, groupIds[i]);
        }
        return registered;
    }

    private static boolean register(GameQuest quest, int sceneId, int groupId) {
        if (AmberFlightExamSupport.ownsGroup(quest, sceneId, groupId)) {
            AmberFlightExamSupport.ensure(quest);
            return true;
        }

        Grasscutter.getLogger().debug("Registering group {}", groupId);

        var scene = quest.getOwner().getWorld().getSceneById(sceneId);
        if (scene == null) return false;

        int suiteId = scene.loadDynamicGroup(groupId);
        if (suiteId == -1) return false;

        quest.getMainQuest()
                .getQuestGroupSuites()
                .add(QuestGroupSuite.of().scene(sceneId).group(groupId).suite(suiteId).build());

        Grasscutter.getLogger()
                .debug(
                        "Registered group {}, suite {} in scene {}",
                        groupId,
                        suiteId,
                        scene.getId());

        return true;
    }
}
