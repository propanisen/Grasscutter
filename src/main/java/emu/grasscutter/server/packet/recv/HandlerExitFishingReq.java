package emu.grasscutter.server.packet.recv;

import static emu.grasscutter.game.fishing.FishingManager.packet;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.ExitFishingRspOuterClass.ExitFishingRsp;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.ExitFishingReq)
public class HandlerExitFishingReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        session.send(packet(PacketOpcodes.ExitFishingRsp, ExitFishingRsp.newBuilder()));
        session.getPlayer().getFishingManager().exit();
    }
}
