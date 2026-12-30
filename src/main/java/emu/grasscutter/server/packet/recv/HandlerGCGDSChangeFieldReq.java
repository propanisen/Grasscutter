package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.gcg.GcgCollection;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GCGDuelMessages.GCGDSChangeFieldReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GCGDSChangeFieldReq)
public class HandlerGCGDSChangeFieldReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        GcgCollection.changeField(session.getPlayer(), GCGDSChangeFieldReq.parseFrom(payload));
    }
}
