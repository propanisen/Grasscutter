package emu.grasscutter.server.packet.recv;

import emu.grasscutter.GameConstants;
import emu.grasscutter.game.beyond.BeyondPlayerProfiles;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetBeyondPlayerInfoReq._GetBeyondPlayerInfoReq;
import emu.grasscutter.net.proto.GetBeyondPlayerInfoRsp._GetBeyondPlayerInfoRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes._GetBeyondPlayerInfoReq)
public final class HandlerGetBeyondPlayerInfoReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _GetBeyondPlayerInfoReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var result = _GetBeyondPlayerInfoRsp.newBuilder().setReason(request.getReason());
        for (int uid : request.getPlayerUidListList().stream().distinct().toList()) {
            // Without an answer for the server's own contacts the list of friends keeps loading. As
            // offline ones they stay out of it.
            if (GameConstants.isServerBotUid(uid)) {
                result.addBeyondPlayerInfo(BeyondPlayerProfiles.serverPresence(uid));
                continue;
            }
            var player = BeyondPlayerProfiles.resolve(session, uid);
            if (player != null) result.addBeyondPlayerInfo(BeyondPlayerProfiles.presence(player));
        }
        var packet = new BasePacket(PacketOpcodes._GetBeyondPlayerInfoRsp, sequence);
        packet.setData(result);
        session.send(packet);
    }
}
