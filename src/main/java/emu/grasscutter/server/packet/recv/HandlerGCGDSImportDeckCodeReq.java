package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.gcg.GcgCollection;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GCGDuelMessages.GCGDSImportDeckCodeReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GCGDSImportDeckCodeReq)
public class HandlerGCGDSImportDeckCodeReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        GcgCollection.importCode(
                session.getPlayer(), GCGDSImportDeckCodeReq.parseFrom(payload).getDeckCode());
    }
}
