package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.city.Bounties;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.HuntingGiveUpReqOuterClass.HuntingGiveUpReq;
import emu.grasscutter.net.proto.HuntingGiveUpRspOuterClass.HuntingGiveUpRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.HuntingGiveUpReq)
public class HandlerHuntingGiveUpReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = HuntingGiveUpReq.parseFrom(payload);
        boolean done = new Bounties(session.getPlayer()).giveUp();
        var rsp =
                HuntingGiveUpRsp.newBuilder()
                        .setHuntingPair(req.getHuntingPair())
                        .setRetcode(done ? 0 : Retcode.RET_FAIL_VALUE);
        var packet = new BasePacket(PacketOpcodes.HuntingGiveUpRsp);
        packet.setData(rsp);
        session.send(packet);
    }
}
