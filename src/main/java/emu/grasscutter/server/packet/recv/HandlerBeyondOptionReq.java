package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.WonderlandLogic;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondGraph._GraphOptionReq;
import emu.grasscutter.server.game.GameSession;

/** The player has chosen something at an object of a Wonderland. The game waits for no answer. */
@Opcodes(PacketOpcodes._BeyondOptionReq)
public final class HandlerBeyondOptionReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _GraphOptionReq.parseFrom(payload);
        WonderlandLogic.choose(session.getPlayer(), request.getEntityId(), request.getOption());
    }
}
