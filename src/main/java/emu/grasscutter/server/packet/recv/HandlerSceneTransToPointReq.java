package emu.grasscutter.server.packet.recv;

import emu.grasscutter.data.GameData;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.SceneTransToPointReqOuterClass.SceneTransToPointReq;
import emu.grasscutter.server.event.player.PlayerTeleportEvent.TeleportType;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketSceneTransToPointRsp;

@Opcodes(PacketOpcodes.SceneTransToPointReq)
public class HandlerSceneTransToPointReq extends PacketHandler {
    /** The Spiral Abyss portal on the map (scene 3, point 25, Musk Reef). */
    static final int ABYSS_SCENE = 3;

    static final int ABYSS_PORTAL_POINT = 25;
    /** Open state of the Spiral Abyss (systemOpenUiId 10, Adventure Rank 20). */
    static final int OPEN_STATE_TOWER = 1301;

    /**
     * The map offers the Spiral Abyss portal as soon as the Abyss is open; the player never walks
     * up to it to unlock it like a waypoint. The server only knew walked-up points and refused the
     * teleport, which the client showed as a server error.
     */
    static boolean isOpenAbyssPortal(int sceneId, int pointId, int towerOpenState) {
        return sceneId == ABYSS_SCENE && pointId == ABYSS_PORTAL_POINT && towerOpenState > 0;
    }

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        SceneTransToPointReq req = SceneTransToPointReq.parseFrom(payload);
        var player = session.getPlayer();

        var pointId = req.getPointId();
        var scenePointEntry =
                pointId > 0 && pointId <= 0xffff
                        ? GameData.getScenePointEntryById(req.getSceneId(), pointId)
                        : null;
        var point = scenePointEntry == null ? null : scenePointEntry.getPointData();
        var destination = point == null ? null : point.getTeleportDestination();

        // Only points the player has unlocked and that no quest has locked again, or a waypoint
        // active in the dungeon the player is in.
        var scene = player.getScene();
        var dungeonManager = scene == null ? null : scene.getDungeonManager();
        boolean dungeonPoint =
                dungeonManager != null
                        && player.getSceneId() == req.getSceneId()
                        && dungeonManager.isWayPointActive(req.getPointId());
        boolean unlocked =
                player.getUnlockedScenePoints(req.getSceneId()).contains(req.getPointId())
                        || isOpenAbyssPortal(
                                req.getSceneId(),
                                req.getPointId(),
                                player.getOpenStates().getOrDefault(OPEN_STATE_TOWER, 0));
        if (destination != null
                && player.getWorld() != null
                && !player.isScenePointHidden(req.getSceneId(), req.getPointId())
                && !player.isScenePointForceLocked(req.getSceneId(), req.getPointId())
                && (dungeonPoint || unlocked)) {
            var pos = destination.clone();
            var home = player.getCurHomeWorld();
            boolean moved =
                    home != null && home.isInHome(player)
                            ? session.getServer()
                                    .getHomeWorldMPSystem()
                                    .leaveCoop(player, req.getSceneId(), pos)
                            : player.getWorld()
                                    .transferPlayerToScene(
                                            player, req.getSceneId(), TeleportType.WAYPOINT, pos);
            if (moved) {
                emu.grasscutter.game.managers.SotSManager.replenishNatlanPhlogistonAtPoint(
                        player, req.getSceneId(), req.getPointId());
                session.send(
                        new PacketSceneTransToPointRsp(player, req.getPointId(), req.getSceneId()));
                return;
            }
        }

        session.send(new PacketSceneTransToPointRsp());
    }
}
