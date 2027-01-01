package emu.grasscutter.game.battlepass;

import emu.grasscutter.game.player.Player;
import emu.grasscutter.server.packet.send.PacketWindy;

/**
 * The client shows "Unlock Gnostic Hymn" even when the pass is paid, and nothing in the messages of
 * the Battle Pass changes that, so a script hides it. The source is tools/battle-pass-button, it
 * belongs to the 7.3.0 client.
 */
public final class BattlePassButton {
    private BattlePassButton() {}

    /** Hides the button until the game is closed. */
    public static void hideWhenPaid(Player player) {
        if (isUseless(player.getBattlePassManager(), player.getSession().isMobile()))
            player.sendPacket(new PacketWindy("battle_pass_button"));
    }

    /** The script is compiled for the Windows client. */
    static boolean isUseless(BattlePassManager pass, boolean mobile) {
        return !mobile && pass != null && pass.isPaid();
    }
}
