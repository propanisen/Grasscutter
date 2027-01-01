package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.city.Bounties;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetCityHuntingOfferReqOuterClass.GetCityHuntingOfferReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GetCityHuntingOfferReq)
public class HandlerGetCityHuntingOfferReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = GetCityHuntingOfferReq.parseFrom(payload);
        new Bounties(session.getPlayer()).sendOffers(req.getCityId());
    }
}
