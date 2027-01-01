package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.city.TribalReputationManager;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.CityReputationDonateReqOuterClass.CityReputationDonateReq;
import emu.grasscutter.net.proto.CityReputationDonateRspOuterClass.CityReputationDonateRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.CityReputationDonateReq)
public class HandlerCityReputationDonateReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = CityReputationDonateReq.parseFrom(payload);
        boolean done = new TribalReputationManager(session.getPlayer())
                        .donate(req.getTribeId(), req.getDonationId());
        var packet = new BasePacket(PacketOpcodes.CityReputationDonateRsp);
        packet.setData(
                CityReputationDonateRsp.newBuilder()
                        .setCityId(req.getCityId())
                        .setTribeId(req.getTribeId())
                        .setDonationId(req.getDonationId())
                        .setRetcode(done ? 0 : Retcode.RET_FAIL_VALUE));
        session.send(packet);
    }
}
