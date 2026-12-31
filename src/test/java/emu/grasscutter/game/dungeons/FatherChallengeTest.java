package emu.grasscutter.game.dungeons;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.dungeon.DungeonChallengeConfigData;
import emu.grasscutter.game.dungeons.challenge.FatherChallenge;
import emu.grasscutter.game.dungeons.challenge.enums.FatherChallengeProperty;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.SceneType;
import emu.grasscutter.game.systems.TestPlayers;
import emu.grasscutter.game.world.TestWorld;
import emu.grasscutter.game.world.World;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.scripts.ScriptLoader;
import emu.grasscutter.scripts.data.SceneGroup;
import emu.grasscutter.server.game.GameServer;
import emu.grasscutter.utils.JsonUtils;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/** Challenges made of parts, as Lua builds them with CreateFatherChallenge. */
@ExtendWith(ServerResourceFixture.class)
final class FatherChallengeTest {
    private static final int SURVIVE_ID = 992201;
    private static final int UNKNOWN_TYPE_ID = 992202;

    private final GameServer server = TestPlayers.server();
    private final Player host = new TestPlayers.TestPlayer(server, 992200);
    private final ClockScene scene = new ClockScene(new World(host));

    @BeforeAll
    static void initializeLua() throws Exception {
        ScriptLoader.init();
    }

    @Test
    void partsThatLastTheWholeTimeCountBeforeTheWholeEnds() {
        withChallengeData(
                () -> {
                    // Like scene 1051: three guarded parts of 400 s each, success = 3.
                    var father = father(3, 1);
                    father.attach(110101, SURVIVE_ID, new int[] {400, 0, 0, 0}, 1, 1);
                    father.attach(110102, SURVIVE_ID, new int[] {400, 0, 0, 0}, 1, 1);
                    father.attach(110103, SURVIVE_ID, new int[] {400, 0, 0, 0}, 1, 1);
                    scene.now = 100;
                    father.start();

                    scene.now = 500;
                    father.onCheckTimeOut();
                    assertTrue(father.inProgress());

                    scene.now = 501;
                    father.onCheckTimeOut();
                    assertFalse(father.inProgress());
                    assertTrue(father.isSuccess());
                    assertEquals(3, father.getSuccessSum());
                    father.getChildren().forEach(c -> assertFalse(c.inProgress()));
                });
    }

    /** 111101095: every solved crystal adds 100 of the 400 the whole needs. */
    @Test
    void scriptsAddToTheSuccessSumUntilTheWholeIsWon() {
        withChallengeData(
                () -> {
                    var father = father(400, 100);
                    scene.now = 10;
                    father.start();
                    for (int i = 0; i < 3; i++) father.modify(FatherChallengeProperty.CUR_SUCC, 100);
                    assertTrue(father.inProgress());
                    father.modify(FatherChallengeProperty.CUR_SUCC, 100);
                    assertFalse(father.inProgress());
                    assertTrue(father.isSuccess());
                });
    }

    @Test
    void scriptsChangeTheTimeThatIsLeft() {
        withChallengeData(
                () -> {
                    var father = father(1, 1);
                    var part = father.attach(268, SURVIVE_ID, new int[] {90, 0, 0, 0}, 0, 1);
                    int whole = father.getTimeLimit();
                    scene.now = 10;
                    father.start();
                    father.modify(FatherChallengeProperty.DURATION, 5);
                    assertEquals(whole + 5, father.getTimeLimit());

                    // Dreamland: 90 seconds from the pickup on, 30 less for a hit.
                    scene.now = 60;
                    part.changeTime(90, false);
                    assertEquals(140, part.getTimeLimit());
                    part.changeTime(-30, true);
                    assertEquals(110, part.getTimeLimit());
                    part.changeTime(-500, true);
                    assertEquals(1, part.getTimeLimit());
                });
    }

    @Test
    void aPartTheServerCannotTrackNeverDecidesSoTheTimeLimitFails() {
        withChallengeData(
                () -> {
                    var father = father(1, 1);
                    father.attach(5, UNKNOWN_TYPE_ID, new int[] {3, 777, 30, 0}, 1, 1);
                    scene.now = 10;
                    father.start();
                    scene.now = 411;
                    father.onCheckTimeOut();
                    assertFalse(father.inProgress());
                    assertFalse(father.isSuccess());
                });
    }

    @Test
    void aFailedPartFailsTheWholeAtItsFailCount() {
        withChallengeData(
                () -> {
                    var father = father(2, 1);
                    var part = father.attach(7, SURVIVE_ID, new int[] {60, 0, 0, 0}, 1, 1);
                    father.attach(8, SURVIVE_ID, new int[] {400, 0, 0, 0}, 1, 1);
                    scene.now = 0;
                    father.start();
                    part.fail();
                    assertFalse(father.inProgress());
                    assertFalse(father.isSuccess());
                });
    }

    private FatherChallenge father(int success, int fail) {
        var father =
                new FatherChallenge(
                        scene, SceneGroup.of(201051003), 110100, 110100, 400, success, fail);
        scene.setChallenge(father);
        return father;
    }

    private static void withChallengeData(Runnable body) {
        var map = GameData.getDungeonChallengeConfigDataMap();
        var added =
                Map.of(
                        SURVIVE_ID,
                        "{id:992201,challengeType:'CHALLENGE_SURVIVE'}",
                        UNKNOWN_TYPE_ID,
                        "{id:992202,challengeType:'CHALLENGE_TRIGGER_COUNT'}");
        added.forEach(
                (id, json) -> map.put(id, JsonUtils.decode(json, DungeonChallengeConfigData.class)));
        try {
            body.run();
        } finally {
            added.keySet().forEach(map::remove);
        }
    }

    private static final class ClockScene extends TestWorld.TestScene {
        private int now;

        ClockScene(World world) {
            super(world, 992203, SceneType.SCENE_DUNGEON);
        }

        @Override
        public int getSceneTimeSeconds() {
            return now;
        }

        @Override
        public void broadcastPacket(BasePacket packet) {}
    }
}
