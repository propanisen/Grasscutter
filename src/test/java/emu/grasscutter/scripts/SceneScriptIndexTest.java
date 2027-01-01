package emu.grasscutter.scripts;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SceneScriptIndexTest {
    @Test
    void scansBlocksAndGroups(@TempDir Path root) throws Exception {
        Files.createDirectories(root.resolve("3"));
        Files.createDirectories(root.resolve("20180"));
        Files.writeString(root.resolve("3/scene3_block3001.lua"), "");
        Files.writeString(root.resolve("3/scene3_group133002202.lua"), "");
        Files.writeString(root.resolve("20180/scene20180.lua"), "");

        var index = SceneScriptIndex.scan(root);

        assertTrue(index.hasBlocks(3));
        assertFalse(index.hasBlocks(20180));
        assertTrue(index.hasGroup(133002202));
        assertFalse(index.hasGroup(133302739));
    }

    @Test
    void knowsWhichNotifiesAnyScriptSends(@TempDir Path root) throws Exception {
        var scenes = root.resolve("Scene");
        Files.createDirectories(scenes.resolve("3"));
        Files.createDirectories(root.resolve("Common"));
        Files.writeString(
                scenes.resolve("3/scene3_group133302728.lua"),
                "function f(context)\n  ScriptLib.AddQuestProgress(context, \"13330272801\")\n"
                        + "  ScriptLib.DelSceneTag(context,3,1101)\nend\n");
        // The prologue's notify comes from another group than its name says.
        Files.writeString(
                scenes.resolve("3/scene3_group133003448.lua"),
                "ScriptLib.AddQuestProgress(context, \"1330030023\")\n");

        var index = SceneScriptIndex.scan(scenes);

        assertEquals(Boolean.TRUE, index.sendsNotify("13330272801"));
        assertEquals(Boolean.TRUE, index.sendsNotify("1330030023"));
        assertEquals(Boolean.FALSE, index.sendsNotify("13330272802"));
        assertNull(SceneScriptIndex.scan(root.resolve("none/Scene")).sendsNotify("13330272802"));
        assertEquals(java.util.Set.of(1101), index.deletedSceneTags());
        // Both questions are answered from the same reading.
        assertEquals(Boolean.TRUE, index.mentions("13330272801"));
        assertEquals(Boolean.FALSE, index.mentions("13330272802"));
        assertNull(SceneScriptIndex.scan(root.resolve("none/Scene")).mentions("13330272801"));
        assertFalse(index.buildsNotifyNames(133302728));
        assertTrue(index.buildsNotifyNames(133104138)); // no script: unknown
    }

    @Test
    void guidePointsDoNotAnswerATalk(@TempDir Path root) throws Exception {
        var folder = Files.createDirectories(root.resolve("20341"));
        Files.writeString(
                folder.resolve("scene20341_group220341008.lua"),
                "inferred_trail = { 8001, 8003 }\nrequire \"Inferred/GuideTrail\"\n");
        Files.writeString(
                folder.resolve("scene20341_group220341001.lua"),
                "require \"Inferred/GuideTrail\"\nrequire \"Inferred/StoryStep\"\n");
        var index = SceneScriptIndex.scan(root);
        assertTrue(index.isSilent(220341008));
        assertFalse(index.isSilent(220341001));
    }

    @Test
    void namesMadeAtRunTimeAreUnknown(@TempDir Path root) throws Exception {
        var scenes = root.resolve("Scene");
        Files.createDirectories(scenes.resolve("3"));
        Files.writeString(
                scenes.resolve("3/scene3_group133104138.lua"),
                "defs.quest_1_success = defs.group_id..\"0101\"\n"
                        + "ScriptLib.AddQuestProgress(context, defs.quest_1_success)\n");
        assertTrue(SceneScriptIndex.scan(scenes).buildsNotifyNames(133104138));
    }

    @Test
    void fallbackDomainsCanBePlayedWithoutBlocks() {
        var index = SceneScriptIndexTestAccess.index();
        assertTrue(index.canPlayScene(40774)); // stand-in domain, no block script
        assertFalse(index.canPlayScene(20180));
        assertTrue(index.canPlayScene(20100));
    }

    @Test
    void missingFolderGivesAnEmptyIndex(@TempDir Path root) {
        var index = SceneScriptIndex.scan(root.resolve("absent"));
        assertFalse(index.hasBlocks(3));
    }
}
