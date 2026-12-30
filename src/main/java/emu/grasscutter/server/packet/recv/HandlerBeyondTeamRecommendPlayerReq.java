package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondPlayerProfiles;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondRecommendPlayerRsp.BeyondTeamRecommendPlayerRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** The players the game suggests to invite into a Wonderland team. */
@Opcodes(PacketOpcodes.BeyondTeamRecommendPlayerReq)
public final class HandlerBeyondTeamRecommendPlayerReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes.BeyondTeamRecommendPlayerRsp, sequence);
        packet.setData(
                BeyondTeamRecommendPlayerRsp.newBuilder()
                        .addAllUidList(BeyondPlayerProfiles.otherPlayers(session.getPlayer())));
        session.send(packet);
    }
}
