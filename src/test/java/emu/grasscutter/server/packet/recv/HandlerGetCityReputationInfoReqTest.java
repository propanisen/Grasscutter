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
    void answersWithTheCityAndAnEmptyReputationInfo() throws Exception {
        assertArrayEquals(
                new byte[] {0x40, 0x01, 0x62, 0x00}, HandlerGetCityReputationInfoReq.response(1));
    }
}
