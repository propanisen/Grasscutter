package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallList.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** The invited player accepts or declines. */
@Opcodes(PacketOpcodes._BeyondHallInviteReplyReq)
public final class HandlerBeyondHallInviteReplyReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondHallInviteReplyReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondHallInviteReplyRsp, sequence);
        var result =
                BeyondHallSystem.answerInvitation(
                        session.getPlayer(), request.getSourceUid(), request.getIsAgree());
        packet.setData(
                _BeyondHallInviteReplyRsp.newBuilder()
                        .setIsAgree(request.getIsAgree())
                        .setRetcode(result.getNumber()));
        session.send(packet);
    }
}
