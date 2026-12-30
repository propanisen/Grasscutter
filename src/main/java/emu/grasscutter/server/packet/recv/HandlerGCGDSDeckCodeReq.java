package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.gcg.GcgCollection;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GCGDuelMessages.GCGDSDeckCodeReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GCGDSDeckCodeReq)
public class HandlerGCGDSDeckCodeReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        GcgCollection.shareCode(
                session.getPlayer(), GCGDSDeckCodeReq.parseFrom(payload).getDeckCode());
    }
}
