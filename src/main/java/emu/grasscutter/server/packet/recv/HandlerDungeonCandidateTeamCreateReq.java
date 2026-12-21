package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.dungeons.DungeonCandidateTeams;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.DungeonCandidateTeamCreateReqOuterClass.DungeonCandidateTeamCreateReq;
import emu.grasscutter.server.game.GameSession;

/** Co-op domain team: see {@link DungeonCandidateTeams}. */
@Opcodes(PacketOpcodes.DungeonCandidateTeamCreateReq)
public class HandlerDungeonCandidateTeamCreateReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var player = session.getPlayer();
        if (player == null) return;
        var req = DungeonCandidateTeamCreateReq.parseFrom(payload);
        var teams = DungeonCandidateTeams.of(session.getServer());
        teams.create(player, req.getDungeonId(), req.getPointId());
    }
}
