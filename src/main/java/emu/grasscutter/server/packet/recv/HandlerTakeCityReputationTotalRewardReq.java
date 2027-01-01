package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.city.TribalReputationManager;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.TakeCityReputationTotalRewardReqOuterClass.TakeCityReputationTotalRewardReq;
import emu.grasscutter.net.proto.TakeCityReputationTotalRewardRspOuterClass.TakeCityReputationTotalRewardRsp;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.TakeCityReputationTotalRewardReq)
public class HandlerTakeCityReputationTotalRewardReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = TakeCityReputationTotalRewardReq.parseFrom(payload);
        boolean done = new TribalReputationManager(session.getPlayer())
                        .takeTotalReward(req.getCityId(), req.getConfigId());
        var packet = new BasePacket(PacketOpcodes.TakeCityReputationTotalRewardRsp);
        packet.setData(
                TakeCityReputationTotalRewardRsp.newBuilder()
                        .setCityId(req.getCityId())
                        .setConfigId(req.getConfigId())
                        .setRetcode(done ? 0 : Retcode.RET_FAIL_VALUE));
        session.send(packet);
    }
}
