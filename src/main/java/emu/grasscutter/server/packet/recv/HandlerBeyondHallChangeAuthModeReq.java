package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallChangeAuthModeReq._BeyondHallChangeAuthModeReq;
import emu.grasscutter.net.proto.BeyondHallChangeAuthModeRsp._BeyondHallChangeAuthModeRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes._BeyondHallChangeAuthModeReq)
public final class HandlerBeyondHallChangeAuthModeReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondHallChangeAuthModeReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondHallChangeAuthModeRsp, sequence);
        var result =
                BeyondHallSystem.changeAuthMode(
                        session.getPlayer(), request.getAuthMode(), request.getHallPasscode());
        packet.setData(
                _BeyondHallChangeAuthModeRsp.newBuilder()
                        .setAuthModeValue(request.getAuthModeValue())
                        .setHallPasscode(request.getHallPasscode())
                        .setRetcode(result.getNumber()));
        session.send(packet);
    }
}
