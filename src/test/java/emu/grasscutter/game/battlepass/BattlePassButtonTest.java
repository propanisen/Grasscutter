package emu.grasscutter.game.battlepass;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.server.packet.send.PacketWindy;
import org.junit.jupiter.api.Test;

final class BattlePassButtonTest {
    @Test
    void onlyAPaidPassOnThePcLosesTheButton() {
        var pass = new BattlePassManager();
        assertFalse(BattlePassButton.isUseless(pass, false));
        pass.setPaid(true);
        assertTrue(BattlePassButton.isUseless(pass, false));
        assertFalse(BattlePassButton.isUseless(pass, true));
        assertFalse(BattlePassButton.isUseless(null, false));
    }

    @Test
    void theScriptIsPartOfTheServer() {
        assertTrue(new PacketWindy("battle_pass_button").getData().length > 900);
    }

    @Test
    void theUnlockItemDoesNothingWhenThePassIsPaid() {
        var pass = new BattlePassManager();
        pass.setPaid(true);
        assertFalse(pass.unlockPaid());
    }
}
