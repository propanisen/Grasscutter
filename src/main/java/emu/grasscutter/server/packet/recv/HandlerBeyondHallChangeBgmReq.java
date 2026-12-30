package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallChange.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes._BeyondHallChangeBgmReq)
public final class HandlerBeyondHallChangeBgmReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondHallChangeBgmReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondHallChangeBgmRsp, sequence);
        var result =
                BeyondHallSystem.changeMusic(session.getPlayer(), request.getBgmId());
        packet.setData(
                _BeyondHallChangeBgmRsp.newBuilder()
                        .setBgmId(request.getBgmId())
                        .setRetcode(result.getNumber()));
        session.send(packet);
    }
}
