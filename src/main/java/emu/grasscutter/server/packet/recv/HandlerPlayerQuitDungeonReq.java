package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.activity.leylinechallenge.LeyLineChallengeCombat;
import emu.grasscutter.game.beyond.BeyondLevelSystem;
import emu.grasscutter.game.gcg.GcgSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.PlayerQuitDungeonReq)
public class HandlerPlayerQuitDungeonReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        if (!GcgSystem.leave(session.getPlayer())
                && !LeyLineChallengeCombat.exit(session.getPlayer())
                && !BeyondLevelSystem.leave(session.getPlayer())) {
            session.getPlayer().getServer().getDungeonSystem().exitDungeon(session.getPlayer());
        }
        session.getPlayer().sendPacket(new BasePacket(PacketOpcodes.PlayerQuitDungeonRsp));
    }
}
