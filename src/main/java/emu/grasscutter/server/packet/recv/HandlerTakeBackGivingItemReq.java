package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.quest.GadgetGivings;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.TakeBackGivingItemReqOuterClass.TakeBackGivingItemReq;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketTakeBackGivingItemRsp;

@Opcodes(PacketOpcodes.TakeBackGivingItemReq)
public final class HandlerTakeBackGivingItemReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int givingId = TakeBackGivingItemReq.parseFrom(payload).getGivingId();
        var player = session.getPlayer();
        if (player == null) return;
        session.send(
                new PacketTakeBackGivingItemRsp(givingId, GadgetGivings.takeBack(player, givingId)));
    }
}
