package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondLevelSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.server.game.GameSession;

/** The game could not load the Wonderland. */
@Opcodes(PacketOpcodes._BeyondLevelLeaveReq)
public final class HandlerBeyondLevelLeaveReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) {
        BeyondLevelSystem.leave(session.getPlayer());
    }
}
