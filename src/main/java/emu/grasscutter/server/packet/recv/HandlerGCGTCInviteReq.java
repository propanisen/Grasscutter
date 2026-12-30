package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.gcg.GcgSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GCGDuelMessages.GCGTCInviteReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.GCGTCInviteReq)
public class HandlerGCGTCInviteReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        GcgSystem.invite(session.getPlayer(), GCGTCInviteReq.parseFrom(payload));
    }
}
