package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.city.TribalBounties;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.TakeHuntingV2OfferReqOuterClass.TakeHuntingV2OfferReq;
import emu.grasscutter.net.proto.TakeHuntingV2OfferRspOuterClass.TakeHuntingV2OfferRsp;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.TakeHuntingV2OfferReq)
public class HandlerTakeHuntingV2OfferReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = TakeHuntingV2OfferReq.parseFrom(payload);
        var bounties = new TribalBounties(session.getPlayer());
        boolean done = bounties.take(req.getRegionId(), req.getTribeId());
        var packet = new BasePacket(PacketOpcodes.TakeHuntingV2OfferRsp);
        packet.setData(
                TakeHuntingV2OfferRsp.newBuilder()
                        .setCityId(req.getCityId())
                        .setRegionId(req.getRegionId())
                        .setTribeId(req.getTribeId())
                        .setRetcode(done ? 0 : Retcode.RET_FAIL_VALUE));
        session.send(packet);
        if (done) bounties.sendAccepted();
    }
}
