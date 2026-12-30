package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.gcg.GcgCollection;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GCGDuelMessages.GCGDSDeleteDeckReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GCGDSDeleteDeckReq)
public class HandlerGCGDSDeleteDeckReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        GcgCollection.delete(session.getPlayer(), GCGDSDeleteDeckReq.parseFrom(payload).getDeckId());
    }
}
