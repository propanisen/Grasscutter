package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondLevelSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** The game wants to load the Wonderland level the player goes into. */
@Opcodes(PacketOpcodes._BeyondLevelPlayFileReq)
public final class HandlerBeyondLevelPlayFileReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        BeyondLevelSystem.sendFile(session.getPlayer(), sequence);
    }
}
