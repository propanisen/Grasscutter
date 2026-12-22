package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.FurnitureMakeCancelReqOuterClass.FurnitureMakeCancelReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.FurnitureMakeCancelReq)
public class HandlerFurnitureMakeCancelReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = FurnitureMakeCancelReq.parseFrom(payload);
        session.getPlayer().getFurnitureManager().cancel(req.getIndex(), req.getMakeId());
    }
}
