package emu.grasscutter.server.packet.send;

import static org.junit.jupiter.api.Assertions.*;

import com.google.protobuf.CodedInputStream;
import emu.grasscutter.net.proto.GetAllMailResultNotifyOuterClass.GetAllMailResultNotify;
import java.util.HashMap;
import org.junit.jupiter.api.Test;

/** The mailbox kept "receiving mail" because the 7.2 page fields were never sent. */
class PacketGetAllMailResultNotifyTest {
    @Test
    void pageFieldsGoOutAsOneAndTheMessageStillParses() throws Exception {
        var message =
                GetAllMailResultNotify.newBuilder()
                        .setTransaction("2-1-0")
                        .setIsCollected(false)
                        .build()
                        .toByteArray();

        byte[] sent = PacketGetAllMailResultNotify.withPageFields(message);

        // The known fields are unchanged.
        var parsed = GetAllMailResultNotify.parseFrom(sent);
        assertEquals("2-1-0", parsed.getTransaction());

        // Every candidate number carries the value 1, none of them is a known field.
        var values = new HashMap<Integer, Long>();
        var in = CodedInputStream.newInstance(sent);
        for (int tag; (tag = in.readTag()) != 0; ) {
            int field = tag >>> 3;
            if ((tag & 7) == 0) values.put(field, in.readUInt64());
            else in.skipField(tag);
        }
        for (int field : PacketGetAllMailResultNotify.PAGE_FIELD_CANDIDATES) {
            assertEquals(1L, values.get(field), "field " + field);
            assertNull(
                    GetAllMailResultNotify.getDescriptor().findFieldByNumber(field),
                    "field " + field + " is a known field");
        }
    }
}
