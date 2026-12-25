package emu.grasscutter.server.packet.recv;

import static emu.grasscutter.game.fishing.FishingManager.packet;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.net.proto.FishCastRodReqOuterClass.FishCastRodReq;
import emu.grasscutter.net.proto.FishCastRodRspOuterClass.FishCastRodRsp;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.FishCastRodReq)
public class HandlerFishCastRodReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = FishCastRodReq.parseFrom(payload);
        int retcode =
                session.getPlayer()
                        .getFishingManager()
                        .cast(new Position(req.getPos()), req.getRodItemId(), req.getBaitItemId());
        session.send(
                packet(
                        PacketOpcodes.FishCastRodRsp,
                        FishCastRodRsp.newBuilder().setRetcode(retcode)));
    }
}
