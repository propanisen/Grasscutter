package emu.grasscutter.game.home;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.binout.HomeworldDefaultSaveData;
import emu.grasscutter.utils.JsonUtils;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The mansion interior was sent without walls, floors, doors and stairs. */
final class HomeRoomDefaultsTest {
    private static final int ROOM = 2202;
    // Same key names as BinOutput/HomeworldDefaultSave/scene2202_home_config.json.
    private static final String JSON =
            """
            {"homeBlockLists": [{"blockId": 1, "persistentFurnitureList": [
                {"id": 360101, "parentFurnitureIndex": 1},
                {"id": 360201, "parentFurnitureIndex": 1, "rot": {"y": 90.0}}]}],
             "bornPos": {"x": -12.0, "z": 11.0}, "djinPos": {"x": -11.0, "y": 1.0, "z": 12.0},
             "doorList": [{"id": 364301, "pos": {"x": 10.0}, "rot": {"y": 180.0}}],
             "stairList": [{"id": 364401, "pos": {"z": 12.5}}], "mainhouse": {}, "tmpVersion": 1, "isSetBornPos": true}
            """;

    private HomeworldDefaultSaveData previous;

    @BeforeEach
    void setUp() {
        previous =
                GameData.getHomeworldDefaultSaveData()
                        .put(ROOM, JsonUtils.decode(JSON, HomeworldDefaultSaveData.class));
    }

    @AfterEach
    void tearDown() {
        if (previous == null) GameData.getHomeworldDefaultSaveData().remove(ROOM);
        else GameData.getHomeworldDefaultSaveData().put(ROOM, previous);
    }

    private static HomeSceneItem room() {
        return HomeSceneItem.parseFrom(GameData.getHomeworldDefaultSaveData().get(ROOM), ROOM);
    }

    @Test
    void newRoomIsSentWithWallsDoorsAndStairs() {
        var proto = room().toProto();
        var block = proto.getBlockArrangementInfoList(0);
        assertEquals(2, block.getPersistentFurnitureListCount());
        assertEquals(0, block.getDeployFurniureListCount());
        assertEquals(90f, block.getPersistentFurnitureList(1).getSpawnRot().getY());
        assertEquals(1, block.getPersistentFurnitureList(0).getParentFurnitureIndex());
        assertTrue(proto.getIsSetBornPos());
        assertEquals(364301, proto.getDoorList(0).getFurnitureId());
        assertEquals(180f, proto.getDoorList(0).getSpawnRot().getY());
        assertEquals(364401, proto.getStairList(0).getFurnitureId());
    }

    @Test
    void roomStoredWithoutWallsIsRepaired() {
        var room = room();
        var block = room.getBlockItems().get(1);
        block.setPersistentFurnitureList(List.of());
        block.setFurnitureListRevision(0);
        var sent = room.restoreRoomDefaults().toProto().getBlockArrangementInfoList(0);
        assertEquals(2, sent.getPersistentFurnitureListCount());
        assertTrue(sent.getIsUnlocked());
        assertEquals(1, room.getTmpVersion());
        assertFalse(room.toProto().hasMainHouse());
        assertEquals(0, sent.getDeployFurniureListCount());
    }

    @Test
    void replacedWallsAreKept() {
        var room = room();
        var block = room.getBlockItems().get(1);
        block.setPersistentFurnitureList(List.of(block.getPersistentFurnitureList().get(0)));
        room.restoreRoomDefaults();
        assertEquals(1, block.getPersistentFurnitureList().size());
    }

    @Test
    void onlyAnUntouchedStartLayoutOfAnotherRealmIsRecognised() {
        var first =
                JsonUtils.decode(
                        """
                        {"homeBlockLists": [], "bornPos": {"x": 1.0}, "mainhouse": {"id": 375101}}
                        """,
                        HomeworldDefaultSaveData.class);
        var own =
                JsonUtils.decode(
                        """
                        {"homeBlockLists": [], "bornPos": {"x": 1.0}, "mainhouse": {"id": 375106}}
                        """,
                        HomeworldDefaultSaveData.class);
        assertTrue(HomeSceneItem.parseFrom(first, 2007).isUntouchedCopyOf(first));
        assertFalse(HomeSceneItem.parseFrom(own, 2007).isUntouchedCopyOf(first));
        var edited = HomeSceneItem.parseFrom(first, 2007);
        edited.setArrangementData(new byte[] {8, 1});
        assertFalse(edited.isUntouchedCopyOf(first));
        var moved = HomeSceneItem.parseFrom(first, 2007);
        moved.setBornPos(new emu.grasscutter.game.world.Position(9, 0, 0));
        assertFalse(moved.isUntouchedCopyOf(first));
    }
}
