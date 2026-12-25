package emu.grasscutter.game.quest.exec;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.quest.*;
import emu.grasscutter.game.quest.enums.QuestExec;
import emu.grasscutter.game.quest.handlers.QuestExecHandler;
import emu.grasscutter.game.world.Scene;
import java.util.Collection;
import java.util.List;

@QuestValueExec(QuestExec.QUEST_EXEC_UNREGISTER_DYNAMIC_GROUP)
public class ExecUnregisterDynamicGroup extends QuestExecHandler {

    @Override
    public boolean execute(
            GameQuest quest, QuestData.QuestExecParam condition, String... paramStr) {
        // The second flag is optional, and it may be missing, as in the cleanup of MQ18000.
        if (paramStr == null || paramStr.length == 0) return false;
        int[] groupIds = ExecTargets.parse(paramStr[0]);
        if (groupIds.length == 0 || quest == null || quest.getOwner() == null) return false;
        var world = quest.getOwner().getWorld();
        if (world == null) return false;

        unregister(
                List.copyOf(world.getScenes().values()),
                quest.getMainQuest().getQuestGroupSuites(),
                groupIds);
        return true;
    }

    static void unregister(
            Collection<Scene> scenes, List<QuestGroupSuite> savedSuites, int... groupIds) {
        for (int groupId : groupIds) {
            // The player may be somewhere else by now, for example in the domain of the quest.
            for (var scene : scenes) {
                if (scene.getLoadedGroups().stream().noneMatch(group -> group.id == groupId))
                    continue;
                scene.unregisterDynamicGroup(groupId);
                Grasscutter.getLogger()
                        .debug("Unregistered group {} in scene {}", groupId, scene.getId());
            }
            // Otherwise the next login would bring the group back.
            savedSuites.removeIf(saved -> saved.getGroup() == groupId);
        }
    }
}
