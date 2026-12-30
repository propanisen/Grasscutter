package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallChange.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes._BeyondHallChangeDescriptionReq)
public final class HandlerBeyondHallChangeDescriptionReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondHallChangeDescriptionReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondHallChangeDescriptionRsp, sequence);
        var result =
                BeyondHallSystem.changeDescription(session.getPlayer(), request.getDescription());
        packet.setData(
                _BeyondHallChangeDescriptionRsp.newBuilder()
                        .setDescription(request.getDescription())
                        .setRetcode(result.getNumber()));
        session.send(packet);
    }
}
