package emu.grasscutter.server.packet.recv;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.home.HomeWorld;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.Opcodes;
import emu.grasscutter.net.packet.PacketHandler;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.server.game.GameSession;
import java.util.ArrayList;

/**
 * 7.3 "Dissolve team" (host) and "back to my world" (guest) in co-op. The message has no name in
 * the 7.3 dump; it carries scene_id = 6 and point_id = 12, both empty when sent from the co-op
 * menu. A guest returns to their own world; the host sends every guest home and plays alone
 * again, also when the guests already left and the host still shows 1/4.
 */
@Opcodes(PacketOpcodes.MpLeaveReq)
public final class HandlerMpLeaveReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        Player player = session.getPlayer();
        if (player == null) return;
        var world = player.getWorld();
        if (world == null || !world.isMultiplayer() || world instanceof HomeWorld) return;
        var mp = session.getServer().getMultiplayerSystem();
        boolean left;
        if (world.getHost() == player) {
            for (Player guest : new ArrayList<>(world.getPlayers())) {
                if (guest != player) mp.kickPlayer(player, guest.getUid());
            }
            left = mp.leaveCoop(player);
        } else {
            left = mp.leaveCoop(player);
        }
        Grasscutter.getLogger()
                .info(
                        "MP leave uid={} host={} ok={}",
                        player.getUid(),
                        world.getHost() == player,
                        left);
    }
}
