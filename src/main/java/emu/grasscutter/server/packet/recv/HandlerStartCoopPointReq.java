package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.StartCoopPointReqOuterClass.StartCoopPointReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.StartCoopPointReq)
public class HandlerStartCoopPointReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = StartCoopPointReq.parseFrom(payload);
        session.getPlayer().getHangoutManager().startPoint(req.getCoopPoint());
    }
}
