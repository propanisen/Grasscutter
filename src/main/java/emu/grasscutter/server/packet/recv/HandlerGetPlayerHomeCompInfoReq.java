package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.*;

@Opcodes(PacketOpcodes.GetPlayerHomeCompInfoReq)
public class HandlerGetPlayerHomeCompInfoReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var player = session.getPlayer();
        session.send(new PacketPlayerHomeCompInfoNotify(player));
        if (player.getRealmList() == null || player.getCurHomeWorld() == null) return;

        // The client asks after every scene load. The current realm data goes along, so the teapot
        // spirit's overview never shows older values.
        session.send(new PacketHomeBasicInfoNotify(player, false));
        session.send(new PacketHomeComfortInfoNotify(player));
        session.send(new PacketHomeResourceNotify(player));
    }
}
