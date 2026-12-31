package emu.grasscutter.game.talk.exec;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.excels.TalkConfigData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.talk.TalkExec;
import emu.grasscutter.scripts.SceneScriptIndexTestAccess;
import emu.grasscutter.utils.JsonUtils;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

/** Talks that report to a script which only places things. */
@ExtendWith(ServerResourceFixture.class)
final class TalkNotifiesSilentGroupTest {
    private static QuestData step(String notify) {
        return JsonUtils.decode(
                """
                {"subId":7716001,"mainId":77160,"finishCond":[
                 {"type":"QUEST_CONTENT_LUA_NOTIFY","param":[0,0],"param_str":"%s","count":1}]}
                """
                        .formatted(notify),
                QuestData.class);
    }

    @Test
    void theActionIsReadFromTheData() {
        var exec =
                JsonUtils.decode(
                        "{\"type\":\"TALK_EXEC_NOTIFY_GROUP_LUA_TALK_FINISH\",\"param\":[\"133709014\"]}",
                        TalkConfigData.TalkExecParam.class);
        assertEquals(TalkExec.TALK_EXEC_NOTIFY_GROUP_LUA_TALK_FINISH, exec.getType());
    }

    @Test
    void onlyNotifiesThatNoScriptSendsAreMissing(@TempDir Path root) throws Exception {
        var scene = Files.createDirectories(root.resolve("Scene/3"));
        Files.writeString(scene.resolve("scene3_group133709014.lua"), "gadgets = {\n}\n");
        Files.writeString(
                scene.resolve("scene3_group133707092.lua"),
                "function a(context)\n ScriptLib.AddQuestProgress(context, \"Q7711005\")\nend\n");
        Files.writeString(
                scene.resolve("scene3_group133107934.lua"), "require \"V3_0/CampChallenge\"\n");
        var index = SceneScriptIndexTestAccess.scan(root.resolve("Scene"));
        assertTrue(index.isSilent(133709014));
        assertTrue(index.isSilent(133523107)); // no script at all
        assertFalse(index.isSilent(133707092));
        assertFalse(index.isSilent(133107934));

        assertEquals(
                List.of("Q7710118"),
                ExecNotifyGroupLuaTalkFinish.missingNotifies(step("Q7710118"), index));
        assertEquals(
                List.of(), ExecNotifyGroupLuaTalkFinish.missingNotifies(step("Q7711005"), index));
    }

    @Test
    void aTalkBelongsToTheStepItBeginsInAndToTheOneOfItsOwnId() {
        var talk = new TalkConfigData();
        talk.setId(7524902);
        assertEquals(Set.of(7524902), ExecNotifyGroupLuaTalkFinish.stepsOf(talk));
        talk.setSteps(List.of(7717105));
        assertEquals(Set.of(7717105, 7524902), ExecNotifyGroupLuaTalkFinish.stepsOf(talk));
    }
}
