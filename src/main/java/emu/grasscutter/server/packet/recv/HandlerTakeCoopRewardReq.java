package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.TakeCoopRewardReqOuterClass.TakeCoopRewardReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.TakeCoopRewardReq)
public class HandlerTakeCoopRewardReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = TakeCoopRewardReq.parseFrom(payload);
        session.getPlayer().getHangoutManager().takeReward(req.getRewardConfigId());
    }
}
