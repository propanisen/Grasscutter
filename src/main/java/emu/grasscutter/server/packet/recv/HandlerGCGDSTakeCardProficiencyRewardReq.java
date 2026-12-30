package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.gcg.GcgCollection;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GCGDuelMessages.GCGDSTakeCardProficiencyRewardReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GCGDSTakeCardProficiencyRewardReq)
public class HandlerGCGDSTakeCardProficiencyRewardReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        GcgCollection.takeProficiencyRewards(
                session.getPlayer(),
                GCGDSTakeCardProficiencyRewardReq.parseFrom(payload).getRewardListList());
    }
}
