package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.TakeFurnitureMakeAllReqOuterClass.TakeFurnitureMakeAllReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes._TakeFurnitureMakeAllReq)
public class HandlerTakeFurnitureMakeAllReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = TakeFurnitureMakeAllReq.parseFrom(payload);
        session.getPlayer().getFurnitureManager().takeAll(req.getTakeInfoListList());
    }
}
