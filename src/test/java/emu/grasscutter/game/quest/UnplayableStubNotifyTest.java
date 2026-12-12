package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.scripts.SceneScriptIndex;
import emu.grasscutter.scripts.SceneScriptIndexTestAccess;
import emu.grasscutter.utils.JsonUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UnplayableStubNotifyTest {
    private static final String STUB =
            "-- Auto-generated spawn data\nlocal base_info = {\n    group_id = %d\n}\n"
                    + "gadgets = {\n}\nsuites = {\n}\n";

    // Snezhnaya Act I, 701104 "Help Paimon out of trouble", as in the 7.2 data.
    private static QuestData paimonTrap(String notify) {
        return JsonUtils.decode(
                """
                {"subId":701104,"mainId":7011,"order":8,"acceptCond":[],"failCond":[],
                 "beginExec":[],
                 "finishExec":[{"type":"QUEST_EXEC_NOTIFY_GROUP_LUA","param":["3","133704009"]},
                               {"type":"QUEST_EXEC_UNREGISTER_DYNAMIC_GROUP","param":["133700006","0"]}],
                 "finishCond":[{"type":"QUEST_CONTENT_LUA_NOTIFY","param":[0,0],"param_str":"%s","count":1}]}
                """
                        .formatted(notify),
                QuestData.class);
    }

    private static SceneScriptIndex scripts(Path root, boolean realTrap) throws Exception {
        var scenes = root.resolve("Scene");
        Files.createDirectories(scenes.resolve("3"));
        Files.writeString(
                scenes.resolve("3/scene3_group133704009.lua"), STUB.formatted(133704009));
        Files.writeString(
                scenes.resolve("3/scene3_group133700006.lua"),
                realTrap
                        ? "function action(context)\n"
                                + "  ScriptLib.AddQuestProgress(context, \"Q70110401\")\nend\n"
                        : STUB.formatted(133700006));
        Files.writeString(
                scenes.resolve("3/scene3_group133000001.lua"),
                "function f(context)\n  ScriptLib.AddQuestProgress(context, \"Q11111101\")\nend\n");
        return SceneScriptIndexTestAccess.scan(scenes);
    }

    @Test
    void notifyThatOnlyStubsCouldSendIsImpossible(@TempDir Path root) throws Exception {
        var index = scripts(root, false);
        assertTrue(index.isStub(133700006));
        var quest = paimonTrap("Q70110401");
        var reason =
                UnplayableQuests.notifyFromStubOnly(quest, quest.getFinishCond().get(0), index);
        assertNotNull(reason);
        assertTrue(reason.contains("Q70110401"), reason);
    }

    @Test
    void aRealScriptOrAKnownNotifyKeepsTheStepPlayable(@TempDir Path root) throws Exception {
        var real = scripts(root.resolve("a"), true);
        var quest = paimonTrap("Q70110401");
        assertFalse(real.isStub(133700006));
        assertNull(UnplayableQuests.notifyFromStubOnly(quest, quest.getFinishCond().get(0), real));

        var stubs = scripts(root.resolve("b"), false);
        var sent = paimonTrap("Q11111101"); // some script writes it
        assertNull(UnplayableQuests.notifyFromStubOnly(sent, sent.getFinishCond().get(0), stubs));
    }
}
