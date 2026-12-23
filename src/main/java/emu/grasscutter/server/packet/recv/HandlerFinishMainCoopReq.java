package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.FinishMainCoopReqOuterClass.FinishMainCoopReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.FinishMainCoopReq)
public class HandlerFinishMainCoopReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = FinishMainCoopReq.parseFrom(payload);
        session.getPlayer()
                .getHangoutManager()
                .finishChapter(req.getId(), req.getEndingSavePointId());
    }
}
