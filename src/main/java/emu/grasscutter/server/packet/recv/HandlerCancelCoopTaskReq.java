package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.CancelCoopTaskReqOuterClass.CancelCoopTaskReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.CancelCoopTaskReq)
public class HandlerCancelCoopTaskReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = CancelCoopTaskReq.parseFrom(payload);
        session.getPlayer().getHangoutManager().cancelChapter(req.getChapterId());
    }
}
