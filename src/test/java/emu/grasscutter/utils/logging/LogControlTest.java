package emu.grasscutter.utils.logging;

import static emu.grasscutter.config.Configuration.GAME_INFO;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ch.qos.logback.core.spi.FilterReply;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.Grasscutter.ServerDebugMode;
import emu.grasscutter.command.commands.LogCommand;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

final class LogControlTest {
    private static final String QUEST_CLASS = "emu.grasscutter.game.quest.QuestManager";
    private static final String HOME_PACKET =
            "emu.grasscutter.server.packet.send.PacketHomeBasicInfoNotify";

    @AfterEach
    void reset() {
        LogControl.normal();
    }

    @Test
    void areasMatchPackagesAndPacketNames() {
        assertTrue(LogArea.QUEST.covers(QUEST_CLASS));
        assertTrue(LogArea.TEAPOT.covers(HOME_PACKET));
        assertFalse(LogArea.QUEST.covers(HOME_PACKET));
        assertFalse(LogArea.QUEST.covers("org.example.QuestThing"));
        assertEquals(LogArea.COOP, LogArea.byName(" CoOp "));
        assertNull(LogArea.byName("nothing"));
    }

    @Test
    void switchedAreasDecideOnlyForTheirClasses() {
        var switched = Map.of(LogArea.QUEST, true, LogArea.TEAPOT, false);
        assertEquals(FilterReply.ACCEPT, LogControl.decide(switched, QUEST_CLASS));
        assertEquals(FilterReply.DENY, LogControl.decide(switched, HOME_PACKET));
        assertEquals(FilterReply.NEUTRAL, LogControl.decide(switched, "emu.grasscutter.Grasscutter"));
    }

    @Test
    void theFilterSeesTheCallingClass() {
        LogControl.normal();
        // This test class is in no area by package; "Coop" in the nested name puts it in one.
        assertFalse(CoopProbe.debugEnabled());
        LogControl.setArea(LogArea.COOP, true);
        assertTrue(CoopProbe.debugEnabled());
        assertFalse(Grasscutter.getLogger().isDebugEnabled());

        LogControl.dev();
        assertTrue(Grasscutter.getLogger().isDebugEnabled());
        LogControl.setArea(LogArea.COOP, false);
        assertFalse(CoopProbe.debugEnabled());
        assertTrue(Grasscutter.getLogger().isInfoEnabled());
    }

    private static final class CoopProbe {
        static boolean debugEnabled() {
            return Grasscutter.getLogger().isDebugEnabled();
        }
    }

    @Test
    void normalAlsoStopsPacketLogging() {
        LogControl.setArea(LogArea.PACKETS, true);
        assertEquals(ServerDebugMode.ALL, GAME_INFO.logPackets);
        LogControl.normal();
        assertEquals(ServerDebugMode.NONE, GAME_INFO.logPackets);
        assertFalse(GAME_INFO.isShowPacketPayload);
    }

    @Test
    void commandHasEveryAreaAndMode() {
        var command = new LogCommand().createCommandLine(null, null);
        for (var area : LogArea.values()) assertNotNull(command.getSubcommands().get(area.label()));
        for (var mode : new String[] {"normal", "dev", "hidden"}) {
            assertNotNull(command.getSubcommands().get(mode));
        }
        command.parseArgs("quest", "on");
        command.parseArgs("hidden", "clear");
    }
}
