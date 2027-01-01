package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.city.TribalBounties;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetHuntingV2OfferReqOuterClass.GetHuntingV2OfferReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GetHuntingV2OfferReq)
public class HandlerGetHuntingV2OfferReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = GetHuntingV2OfferReq.parseFrom(payload);
        new TribalBounties(session.getPlayer()).sendOffers(req.getCityId());
    }
}
