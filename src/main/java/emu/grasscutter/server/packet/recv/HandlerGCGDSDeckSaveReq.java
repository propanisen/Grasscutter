package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.gcg.GcgCollection;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GCGDuelMessages.GCGDSDeckSaveReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GCGDSDeckSaveReq)
public class HandlerGCGDSDeckSaveReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        GcgCollection.save(session.getPlayer(), GCGDSDeckSaveReq.parseFrom(payload));
    }
}
