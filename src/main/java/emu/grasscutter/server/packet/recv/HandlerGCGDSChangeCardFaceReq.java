package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.gcg.GcgCollection;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GCGDuelMessages.GCGDSChangeCardFaceReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GCGDSChangeCardFaceReq)
public class HandlerGCGDSChangeCardFaceReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = GCGDSChangeCardFaceReq.parseFrom(payload);
        GcgCollection.changeFace(session.getPlayer(), request.getCardId(), request.getFaceType());
    }
}
