package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.gcg.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GCGDuelMessages.GCGDSChangeCurDeckReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GCGDSChangeCurDeckReq)
public class HandlerGCGDSChangeCurDeckReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int deck = GCGDSChangeCurDeckReq.parseFrom(payload).getDeckId();
        if (deck == GcgAutoButton.ON || deck == GcgAutoButton.OFF)
            GcgSystem.pressAuto(session.getPlayer(), deck == GcgAutoButton.ON);
        else GcgCollection.choose(session.getPlayer(), deck);
    }
}
