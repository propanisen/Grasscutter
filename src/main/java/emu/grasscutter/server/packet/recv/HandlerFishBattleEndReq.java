package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.FishBattleEndReqOuterClass.FishBattleEndReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.FishBattleEndReq)
public class HandlerFishBattleEndReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        session.getPlayer()
                .getFishingManager()
                .endBattle(FishBattleEndReq.parseFrom(payload).getBattleResult());
    }
}
