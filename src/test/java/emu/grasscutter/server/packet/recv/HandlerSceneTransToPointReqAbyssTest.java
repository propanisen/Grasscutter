package emu.grasscutter.server.packet.recv;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class HandlerSceneTransToPointReqAbyssTest {
    @Test
    void abyssPortalIsOpenOnceTheAbyssIs() {
        assertTrue(HandlerSceneTransToPointReq.isOpenAbyssPortal(3, 25, 1));
        assertFalse(HandlerSceneTransToPointReq.isOpenAbyssPortal(3, 25, 0));
        assertFalse(HandlerSceneTransToPointReq.isOpenAbyssPortal(3, 26, 1));
        assertFalse(HandlerSceneTransToPointReq.isOpenAbyssPortal(5, 25, 1));
    }
}
