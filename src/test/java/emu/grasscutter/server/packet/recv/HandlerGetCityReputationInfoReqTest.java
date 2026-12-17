package emu.grasscutter.server.packet.recv;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HandlerGetCityReputationInfoReqTest {
    @Test
    void readsTheCityFromTheRequestSeenInTheLog() throws Exception {
        // 7.3: city id in field 10 (7.2 sent hex=2001, field 4, for Hertha in Mondstadt).
        assertEquals(1, HandlerGetCityReputationInfoReq.cityId(new byte[] {0x50, 0x01}));
        assertEquals(0, HandlerGetCityReputationInfoReq.cityId(new byte[0]));
    }

    @Test
    void answersThatTheReputationIsNotOpen() throws Exception {
        // 7.3: retcode 7109 (RET_CITY_REPUTATION_ENTRANCE_NOT_OPEN) in field 11, city 1 in field 5
        assertArrayEquals(
                new byte[] {0x58, (byte) 0xC5, 0x37, 0x28, 0x01},
                HandlerGetCityReputationInfoReq.response(1));
    }
}
