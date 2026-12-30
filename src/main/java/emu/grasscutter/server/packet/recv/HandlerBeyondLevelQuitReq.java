package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondLevelSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.server.game.GameSession;

/** The player gives up a Wonderland in the menu of its exit button. */
@Opcodes(PacketOpcodes._BeyondLevelQuitReq)
public final class HandlerBeyondLevelQuitReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) {
        BeyondLevelSystem.leave(session.getPlayer());
    }
}
