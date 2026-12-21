package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.dungeons.DungeonCandidateTeams;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.DungeonCandidateTeamLeaveReqOuterClass.DungeonCandidateTeamLeaveReq;
import emu.grasscutter.server.game.GameSession;

/** Co-op domain team: see {@link DungeonCandidateTeams}. */
@Opcodes(PacketOpcodes.DungeonCandidateTeamLeaveReq)
public class HandlerDungeonCandidateTeamLeaveReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var player = session.getPlayer();
        if (player == null) return;
        var req = DungeonCandidateTeamLeaveReq.parseFrom(payload);
        var teams = DungeonCandidateTeams.of(session.getServer());
        teams.leave(player, emu.grasscutter.net.proto.DungeonCandidateTeamPlayerLeaveReasonOuterClass.DungeonCandidateTeamPlayerLeaveReason.DungeonCandidateTeamPlayerLeaveReason_NORMAL);
    }
}
