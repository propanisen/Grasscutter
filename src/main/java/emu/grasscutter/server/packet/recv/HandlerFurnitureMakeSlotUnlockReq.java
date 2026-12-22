package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.FurnitureMakeSlotUnlockReqOuterClass.FurnitureMakeSlotUnlockReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes._FurnitureMakeSlotUnlockReq)
public class HandlerFurnitureMakeSlotUnlockReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = FurnitureMakeSlotUnlockReq.parseFrom(payload);
        session.getPlayer().getFurnitureManager().unlockMakeSlot(req.getFurnitureMakeSlotNum());
    }
}
