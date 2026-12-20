package emu.grasscutter.game.activity.leylinechallenge;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.net.packet.PacketOpcodes;
import org.junit.jupiter.api.Test;

/** 7.3 field numbers of the domain matchmaking packets, from the named 7.3 dump. */
final class DomainMatchProtocolTest {
    @Test
    void startMatchRsp() throws Exception {
        var packet = StygianProtocol.startMatch(1, 5203, 1204);
        assertEquals(PacketOpcodes.PlayerStartMatchRsp, packet.getOpcode());
        var f = StygianProtocol.fields(packet.getData());
        assertEquals(1204, f.get(15)); // retcode
        assertEquals(1, f.get(9)); // match_type
        assertEquals(5203, f.get(12)); // dungeon_id
    }

    @Test
    void matchInfoAndSuccess() throws Exception {
        var info = StygianProtocol.fields(StygianProtocol.matchInfo(5203, 2, 1000).getData());
        assertEquals(5203, info.get(4));
        assertEquals(1, info.get(7));
        assertEquals(1000, info.get(11));
        assertEquals(2, info.get(13));
        var succ = StygianProtocol.fields(StygianProtocol.matchSuccess(5203, 2, 1030).getData());
        assertEquals(5203, succ.get(6));
        assertEquals(2, succ.get(7));
        assertEquals(1, succ.get(13));
        assertEquals(1030, succ.get(15));
    }

    @Test
    void stopCancelConfirmAgreed() throws Exception {
        var stop = StygianProtocol.fields(StygianProtocol.matchStop(2, 1).getData());
        assertEquals(2, stop.get(11));
        assertEquals(1, stop.get(7));
        assertEquals(1, stop.get(15));
        var cancel = StygianProtocol.fields(StygianProtocol.cancelMatch(1, 1563).getData());
        assertEquals(1563, cancel.get(6));
        assertEquals(1, cancel.get(4));
        var confirm =
                StygianProtocol.fields(StygianProtocol.confirmMatch(1, true, false, 0).getData());
        assertEquals(1, confirm.get(2));
        assertEquals(1, confirm.get(7));
        var agreed = StygianProtocol.fields(StygianProtocol.matchAgreedResult(2, 1, 0).getData());
        assertEquals(2, agreed.get(10));
        assertEquals(1, agreed.get(13));
    }

    @Test
    void onlyStygianDungeonsUseTheSchedule() {
        assertTrue(StygianMatchmaking.isStygian(20003));
        assertTrue(StygianMatchmaking.isStygian(20005));
        assertFalse(StygianMatchmaking.isStygian(5203));
    }
}
