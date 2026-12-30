package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.WonderlandLogic;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondGraph._GraphBubbleReq;
import emu.grasscutter.server.game.GameSession;

/** The player has read the text bubble of an object of a Wonderland to its end. */
@Opcodes(PacketOpcodes._BeyondBubbleReq)
public final class HandlerBeyondBubbleReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        WonderlandLogic.readBubble(session.getPlayer(), _GraphBubbleReq.parseFrom(payload));
    }
}
