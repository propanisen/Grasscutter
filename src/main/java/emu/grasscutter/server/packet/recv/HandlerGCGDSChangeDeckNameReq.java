package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.gcg.GcgCollection;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GCGDuelMessages.GCGDSChangeDeckNameReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GCGDSChangeDeckNameReq)
public class HandlerGCGDSChangeDeckNameReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        GcgCollection.rename(session.getPlayer(), GCGDSChangeDeckNameReq.parseFrom(payload));
    }
}
