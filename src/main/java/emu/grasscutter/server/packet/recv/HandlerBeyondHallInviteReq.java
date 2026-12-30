package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallList.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** The owner of a hall invites another player. */
@Opcodes(PacketOpcodes._BeyondHallInviteReq)
public final class HandlerBeyondHallInviteReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondHallInviteReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondHallInviteRsp, sequence);
        var result = BeyondHallSystem.invite(session.getPlayer(), request.getTargetUid());
        packet.setData(
                _BeyondHallInviteRsp.newBuilder()
                        .setTargetUid(request.getTargetUid())
                        .setRetcode(result.getNumber()));
        session.send(packet);
    }
}
