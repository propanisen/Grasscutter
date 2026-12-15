package emu.grasscutter.server.packet.recv;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HandlerGetCityReputationInfoReqTest {
    @Test
    void readsTheCityFromTheRequestSeenInTheLog() throws Exception {
        // logs/unhandled-packets.log: opcode=26100 len=2 hex=2001 (Hertha, Mondstadt).
        assertEquals(1, HandlerGetCityReputationInfoReq.cityId(new byte[] {0x20, 0x01}));
        assertEquals(0, HandlerGetCityReputationInfoReq.cityId(new byte[0]));
    }

    @Test
    void answersThatTheReputationIsNotOpen() throws Exception {
        // retcode 7109 (RET_CITY_REPUTATION_ENTRANCE_NOT_OPEN) in field 5, city 1 in field 8
        assertArrayEquals(
                new byte[] {0x28, (byte) 0xC5, 0x37, 0x40, 0x01},
                HandlerGetCityReputationInfoReq.response(1));
    }
}
