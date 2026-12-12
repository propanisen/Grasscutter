package emu.grasscutter.server.packet.recv;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.data.common.PointData;
import emu.grasscutter.utils.JsonUtils;
import org.junit.jupiter.api.Test;

class HandlerSceneTransToPointReqPortalTest {
    private static PointData point(String json) {
        return JsonUtils.decode(json, PointData.class);
    }

    @Test
    void portalOpenFromTheStartCanBeUsed() {
        // Scene 3, point 25: the portal at Stormterror's Lair, as in the 7.2 data.
        var lair =
                point(
                        """
                        {"$type": "SceneTransPoint", "type": "PORTAL", "unlocked": true,
                         "gadgetId": 70110003, "areaId": 1,
                         "pos": {"x": 1558.2, "y": 376.1, "z": -2085.19},
                         "tranPos": {"x": 1649.37, "y": 206.98, "z": -2588.83}}
                        """);
        assertTrue(HandlerSceneTransToPointReq.isOpenPortal(lair));
    }

    @Test
    void otherPointsStillNeedToBeUnlocked() {
        assertFalse(
                HandlerSceneTransToPointReq.isOpenPortal(
                        point("{\"$type\": \"SceneTransPoint\", \"type\": \"PORTAL\"}")));
        assertFalse(
                HandlerSceneTransToPointReq.isOpenPortal(
                        point("{\"$type\": \"SceneTransPoint\", \"unlocked\": true}")));
        assertFalse(
                HandlerSceneTransToPointReq.isOpenPortal(
                        point(
                                "{\"$type\": \"SceneBuildingPoint\", \"type\": \"TOWER\","
                                        + " \"unlocked\": true}")));
        assertFalse(HandlerSceneTransToPointReq.isOpenPortal(null));
    }
}
