package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.EnterFishingReqOuterClass.EnterFishingReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.EnterFishingReq)
public class HandlerEnterFishingReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = EnterFishingReq.parseFrom(payload);
        session.getPlayer().getFishingManager().requestEnter(req.getFishPoolId());
    }
}
