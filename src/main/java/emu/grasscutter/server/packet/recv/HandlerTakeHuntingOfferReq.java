package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.city.Bounties;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.TakeHuntingOfferReqOuterClass.TakeHuntingOfferReq;
import emu.grasscutter.net.proto.TakeHuntingOfferRspOuterClass.TakeHuntingOfferRsp;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.TakeHuntingOfferReq)
public class HandlerTakeHuntingOfferReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = TakeHuntingOfferReq.parseFrom(payload);
        boolean done = new Bounties(session.getPlayer()).take(req.getCityId(), req.getHuntingPair());
        var rsp =
                TakeHuntingOfferRsp.newBuilder()
                        .setHuntingPair(req.getHuntingPair())
                        .setCityId(req.getCityId())
                        .setRetcode(done ? 0 : Retcode.RET_FAIL_VALUE);
        var packet = new BasePacket(PacketOpcodes.TakeHuntingOfferRsp);
        packet.setData(rsp);
        session.send(packet);
    }
}
