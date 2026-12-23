package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.SaveCoopDialogReqOuterClass.SaveCoopDialogReq;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketSaveCoopDialogRsp;

@Opcodes(PacketOpcodes.SaveCoopDialogReq)
public class HandlerSaveCoopDialogReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = SaveCoopDialogReq.parseFrom(payload);
        session.send(new PacketSaveCoopDialogRsp(req.getChapterId(), req.getDialogId()));
    }
}
