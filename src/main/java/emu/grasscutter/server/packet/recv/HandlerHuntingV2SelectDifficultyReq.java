package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.city.TribalBounties;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.HuntingV2SelectDifficultyReqOuterClass.HuntingV2SelectDifficultyReq;
import emu.grasscutter.net.proto.HuntingV2SelectDifficultyRspOuterClass.HuntingV2SelectDifficultyRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.HuntingV2SelectDifficultyReq)
public class HandlerHuntingV2SelectDifficultyReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = HuntingV2SelectDifficultyReq.parseFrom(payload);
        var bounties = new TribalBounties(session.getPlayer());
        boolean done = bounties.start(req.getGroupId(), req.getDifficultyLevel());
        var packet = new BasePacket(PacketOpcodes.HuntingV2SelectDifficultyRsp);
        packet.setData(
                HuntingV2SelectDifficultyRsp.newBuilder()
                        .setGroupId(req.getGroupId())
                        .setDifficultyLevel(req.getDifficultyLevel())
                        .setRetcode(done ? 0 : Retcode.RET_FAIL_VALUE));
        session.send(packet);
        if (done) bounties.announce();
    }
}
