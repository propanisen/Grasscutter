package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.city.TribalBounties;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.HuntingV2GiveUpReqOuterClass.HuntingV2GiveUpReq;
import emu.grasscutter.net.proto.HuntingV2GiveUpRspOuterClass.HuntingV2GiveUpRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.HuntingV2GiveUpReq)
public class HandlerHuntingV2GiveUpReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = HuntingV2GiveUpReq.parseFrom(payload);
        var bounties = new TribalBounties(session.getPlayer());
        boolean done = bounties.giveUp(req.getRegionId());
        var packet = new BasePacket(PacketOpcodes.HuntingV2GiveUpRsp);
        packet.setData(
                HuntingV2GiveUpRsp.newBuilder()
                        .setCityId(req.getCityId())
                        .setRegionId(req.getRegionId())
                        .setRetcode(done ? 0 : Retcode.RET_FAIL_VALUE));
        session.send(packet);
        if (done) bounties.sendAccepted();
    }
}
