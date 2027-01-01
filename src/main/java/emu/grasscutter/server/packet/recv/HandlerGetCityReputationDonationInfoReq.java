package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.city.TribalReputationManager;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetCityReputationDonationInfoReqOuterClass.GetCityReputationDonationInfoReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GetCityReputationDonationInfoReq)
public class HandlerGetCityReputationDonationInfoReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = GetCityReputationDonationInfoReq.parseFrom(payload);
        new TribalReputationManager(session.getPlayer()).sendDonations(req.getCityId());
    }
}
