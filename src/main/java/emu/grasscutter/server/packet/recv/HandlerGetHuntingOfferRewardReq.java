package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.city.Bounties;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetHuntingOfferRewardReqOuterClass.GetHuntingOfferRewardReq;
import emu.grasscutter.net.proto.GetHuntingOfferRewardRspOuterClass.GetHuntingOfferRewardRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GetHuntingOfferRewardReq)
public class HandlerGetHuntingOfferRewardReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = GetHuntingOfferRewardReq.parseFrom(payload);
        var bounties = new Bounties(session.getPlayer());
        boolean done = bounties.takeReward(req.getHuntingPair());
        var rsp =
                GetHuntingOfferRewardRsp.newBuilder()
                        .setHuntingPair(req.getHuntingPair())
                        .setCityId(req.getCityId())
                        .setRetcode(done ? 0 : Retcode.RET_FAIL_VALUE);
        var packet = new BasePacket(PacketOpcodes.GetHuntingOfferRewardRsp);
        packet.setData(rsp);
        session.send(packet);
        if (!done) return;
        // The open page does not ask again; it keeps its button and its points otherwise.
        HandlerGetCityReputationInfoReq.send(session, req.getCityId());
        bounties.sendOffers(req.getCityId());
    }
}
