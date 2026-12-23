package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.quest.TribalChronicles;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketCoopDataNotify;
import emu.grasscutter.server.packet.send.PacketMainCoopUpdateNotify;
import emu.grasscutter.server.packet.send.PacketPersonalLineAllDataRsp;

@Opcodes(PacketOpcodes.PersonalLineAllDataReq)
public class HandlerPersonalLineAllDataReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        session.send(new PacketPersonalLineAllDataRsp(session.getPlayer()));
        TribalChronicles.refresh(session.getPlayer());
        session.send(new PacketCoopDataNotify(session.getPlayer()));
        // Without this the client forgets a running chapter on a scene change, and the character
        // of the Hangout Event cannot be talked to.
        var started = session.getPlayer().getHangoutManager().startedChapters();
        if (!started.isEmpty()) session.send(new PacketMainCoopUpdateNotify(started));
    }
}
