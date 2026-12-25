package emu.grasscutter.server.packet.recv;

import static emu.grasscutter.game.fishing.FishingManager.packet;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.StartFishingReqOuterClass.StartFishingReq;
import emu.grasscutter.net.proto.StartFishingRspOuterClass.StartFishingRsp;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.StartFishingReq)
public class HandlerStartFishingReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = StartFishingReq.parseFrom(payload);
        session.send(
                packet(
                        PacketOpcodes.StartFishingRsp,
                        StartFishingRsp.newBuilder().setFishPoolId(req.getFishPoolId())));
    }
}
