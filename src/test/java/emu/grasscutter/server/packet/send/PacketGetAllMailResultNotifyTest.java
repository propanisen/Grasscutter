package emu.grasscutter.server.packet.send;

import static org.junit.jupiter.api.Assertions.assertEquals;

import emu.grasscutter.net.proto.GetAllMailResultNotifyOuterClass.GetAllMailResultNotify;
import org.junit.jupiter.api.Test;

class PacketGetAllMailResultNotifyTest {
    /**
     * 7.3 GetAllMailResultNotify: retcode is 11 and is_collected 3, the two unnamed uint32s 4 and
     * 2 are the page fields. Writing 1 onto 11 made the client show "internal server error".
     */
    @Test
    void pageFieldsUseThe73Numbers() {
        var fields = GetAllMailResultNotify.getDescriptor();
        assertEquals(4, fields.findFieldByName("total_page_count").getNumber());
        assertEquals(2, fields.findFieldByName("page_index").getNumber());
        assertEquals(11, fields.findFieldByName("retcode").getNumber());
        assertEquals(3, fields.findFieldByName("is_collected").getNumber());
    }
}
