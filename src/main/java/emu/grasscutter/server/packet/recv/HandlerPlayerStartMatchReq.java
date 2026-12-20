package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.activity.leylinechallenge.StygianMatchmaking;
import emu.grasscutter.game.activity.leylinechallenge.StygianProtocol;
import emu.grasscutter.net.packet.Opcodes;
import emu.grasscutter.net.packet.PacketHandler;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.server.game.GameSession;

/**
 * 7.3 PlayerStartMatchReq: uint32 mp_play_id = 1; uint32 match_id = 2; uint32 dungeon_id = 11;
 * MatchType match_type = 15. Domains (match type 1) are matched with another player who asks for
 * the same domain.
 */
@Opcodes(PacketOpcodes.PlayerStartMatchReq)
public final class HandlerPlayerStartMatchReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var p = session.getPlayer();
        if (p == null) return;
        var f = StygianProtocol.fields(payload);
        int matchType = f.getOrDefault(15, 0);
        int dungeon = f.getOrDefault(11, 0);
        StygianMatchmaking.of(p.getServer())
                .start(p, matchType, dungeon, f.getOrDefault(1, 0), f.getOrDefault(2, 0));
    }
}
