package emu.grasscutter.server.packet.send;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.binout.ScenePointEntry;
import emu.grasscutter.data.common.PointData;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Building doors that the game data opens from the start must reach the client as unlocked. The
 * points below are copied from scene3_point.json (Mondstadt).
 */
class PacketGetScenePointRspOpenDoorTest {
    private static final int SCENE = 3;
    private static final int KNIGHTS_DOOR = 27;
    private static final int EVENT_DOOR = 1554;
    private static final int WAYPOINT = 7;

    @AfterEach
    void restore() {
        for (int id : new int[] {KNIGHTS_DOOR, EVENT_DOOR, WAYPOINT}) {
            GameData.getScenePointEntryMap().remove((SCENE << 16) + id);
        }
    }

    @Test
    void doorOpenFromTheStartIsUnlocked() {
        put(
                KNIGHTS_DOOR,
                """
                {"$type":"PersonalSceneJumpPoint","tranSceneId":1004,"gadgetId":70010002,
                 "unlocked":true,"titleTextID":"UI_SCENE_ENTRY_ENTER_KNIGHT"}
                """);
        assertTrue(PacketGetScenePointRsp.isOpenDoor(SCENE, KNIGHTS_DOOR));
    }

    @Test
    void lockedDoorsAndWaypointsStayClosed() {
        // The same headquarters door leads elsewhere during an event and starts locked.
        put(
                EVENT_DOOR,
                """
                {"$type":"PersonalSceneJumpPoint","tranSceneId":1010,"gadgetId":70010002}
                """);
        // A waypoint the player has to unlock, even when the data flags it.
        put(WAYPOINT, "{\"$type\":\"SceneTransPoint\",\"unlocked\":true}");
        assertFalse(PacketGetScenePointRsp.isOpenDoor(SCENE, EVENT_DOOR));
        assertFalse(PacketGetScenePointRsp.isOpenDoor(SCENE, WAYPOINT));
        assertFalse(PacketGetScenePointRsp.isOpenDoor(SCENE, 65000));
    }

    private static void put(int id, String json) {
        var point = new Gson().fromJson(json, PointData.class);
        point.setId(id);
        GameData.getScenePointEntryMap().put((SCENE << 16) + id, new ScenePointEntry(SCENE, point));
    }
}
