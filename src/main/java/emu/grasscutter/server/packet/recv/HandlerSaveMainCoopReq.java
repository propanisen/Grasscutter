package emu.grasscutter.server.packet.recv;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.SaveMainCoopReqOuterClass.SaveMainCoopReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.SaveMainCoopReq)
public class HandlerSaveMainCoopReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = SaveMainCoopReq.parseFrom(payload);
        // The request also carries the story variables in two maps whose 7.3 numbers are unknown.
        Grasscutter.getLogger()
                .debug(
                        "Hangout Event {} save point {}, other fields: {}",
                        req.getId(),
                        req.getSavePointId(),
                        req.getUnknownFields().asMap().keySet());
        session.getPlayer()
                .getHangoutManager()
                .saveProgress(req.getId(), req.getSavePointId(), req.getSelfConfidence());
    }
}
