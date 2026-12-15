package emu.grasscutter.server.packet.recv;

import emu.grasscutter.data.GameData;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.SceneTransToPointReqOuterClass.SceneTransToPointReq;
import emu.grasscutter.server.event.player.PlayerTeleportEvent.TeleportType;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketSceneTransToPointRsp;

@Opcodes(PacketOpcodes.SceneTransToPointReq)
public class HandlerSceneTransToPointReq extends PacketHandler {
    /**
     * A portal that the game data marks as open from the start ({@code "type": "PORTAL"},
     * {@code "unlocked": true}), such as the one at Stormterror's Lair (scene 3, point 25). The
     * player never walks up to unlock it like a waypoint, and the map offers it right away. The
     * server only knew walked-up points and refused the teleport, which the client showed as a
     * server error.
     */
    static boolean isOpenPortal(emu.grasscutter.data.common.PointData point) {
        return point != null && point.isUnlocked() && "PORTAL".equals(point.getPointType());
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
                        || isOpenPortal(point);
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
