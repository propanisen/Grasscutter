package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallList.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes._BeyondJoinHallReq)
public final class HandlerBeyondJoinHallReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondJoinHallReq.parseFrom(payload);
        var player = session.getPlayer();
        if (BeyondHallSystem.needsPasscode(player, request.getHallGuid())) {
            // The answer to this request follows when the password is right.
            var question = new BasePacket(PacketOpcodes._BeyondHallPasscodeNotify);
            question.setData(
                    _BeyondHallPasscodeNotify.newBuilder()
                            .setHallGuid(request.getHallGuid())
                            .setToken(System.currentTimeMillis()));
            session.send(question);
            return;
        }
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondJoinHallRsp, sequence);
        var result = BeyondHallSystem.joinHall(player, request.getHallGuid(), 0);
        packet.setData(
                _BeyondJoinHallRsp.newBuilder()
                        .setHallGuid(request.getHallGuid())
                        .setBLGJBENBHEK(request.getBLGJBENBHEK())
                        .setRetcode(result.getNumber()));
        session.send(packet);
    }
}
