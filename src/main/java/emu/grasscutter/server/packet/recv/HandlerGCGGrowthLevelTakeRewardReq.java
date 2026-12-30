package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.gcg.GcgCollection;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GCGDuelMessages.GCGGrowthLevelTakeRewardReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GCGGrowthLevelTakeRewardReq)
public class HandlerGCGGrowthLevelTakeRewardReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        GcgCollection.takeLevelReward(
                session.getPlayer(), GCGGrowthLevelTakeRewardReq.parseFrom(payload).getLevel());
    }
}
