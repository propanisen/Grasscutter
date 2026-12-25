package emu.grasscutter.game.quest.exec;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.props.SceneType;
import emu.grasscutter.game.quest.QuestGroupSuite;
import emu.grasscutter.game.world.TestWorld;
import emu.grasscutter.game.world.World;
import emu.grasscutter.scripts.data.SceneGroup;
import java.util.*;
import org.junit.jupiter.api.Test;

class ExecTargetsTest {
    @Test
    void readsOneTargetAndSeveral() {
        assertArrayEquals(new int[] {133002059}, ExecTargets.parse("133002059"));
        assertArrayEquals(new int[] {1286, 1287}, ExecTargets.parse("1286, 1287"));
        assertEquals(0, ExecTargets.parse("").length);
        assertEquals(0, ExecTargets.parse("1,x").length);
        assertEquals(0, ExecTargets.parse(null).length);
    }

    @Test
    void unregistersEveryGroupInWhicheverSceneItIsLoaded() {
        var world = TestWorld.create(new TestWorld.TestPlayer());
        var scene = new RecordingScene(world);
        scene.getLoadedGroups().add(SceneGroup.of(133403543));
        scene.getLoadedGroups().add(SceneGroup.of(1));
        var suites = new ArrayList<QuestGroupSuite>();
        for (int group : new int[] {133403543, 133403785, 1})
            suites.add(QuestGroupSuite.of().scene(3).group(group).suite(1).build());

        ExecUnregisterDynamicGroup.unregister(List.of(scene), suites, 133403543, 133403785);

        assertEquals(List.of(133403543), scene.unregistered);
        assertEquals(1, suites.size());
        assertEquals(1, suites.get(0).getGroup());
    }

    private static final class RecordingScene extends TestWorld.TestScene {
        private final List<Integer> unregistered = new ArrayList<>();

        private RecordingScene(World world) {
            super(world, 3, SceneType.SCENE_WORLD);
        }

        @Override
        public boolean unregisterDynamicGroup(int groupId) {
            this.unregistered.add(groupId);
            return true;
        }
    }
}
