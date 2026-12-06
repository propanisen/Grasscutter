package emu.grasscutter.game.player;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.net.proto.PlayerPropChangeNotifyOuterClass.PlayerPropChangeNotify;
import emu.grasscutter.net.proto.PlayerPropChangeReasonNotifyOuterClass.PlayerPropChangeReasonNotify;
import org.junit.jupiter.api.Test;

class ExpGainDisplayTest {
    @Test
    void aLevelUpShowsTheGainNotTheDropInTheBar() throws Exception {
        // 2539 of 2875 EXP, plus 1150: level up, 814 into the next level.
        var packets = new Player().expPackets(2539, 814, 1150);

        var reason = PlayerPropChangeReasonNotify.parseFrom(packets.get(0).getData());
        assertEquals(2539f, reason.getOldValue());
        assertEquals(814f, reason.getCurValue());

        var change = PlayerPropChangeNotify.parseFrom(packets.get(2).getData());
        // New minus old would be -1725, which the client showed as +4294963571.
        assertEquals(1150, change.getPropDelta());
    }
}
