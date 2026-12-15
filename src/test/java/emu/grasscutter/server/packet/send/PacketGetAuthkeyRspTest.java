package emu.grasscutter.server.packet.send;

import static org.junit.jupiter.api.Assertions.*;

import com.google.protobuf.ByteString;
import com.google.protobuf.UnknownFieldSet;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.net.proto.GetAuthkeyRspOuterClass.GetAuthkeyRsp;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(ServerResourceFixture.class)
class PacketGetAuthkeyRspTest {
    @Test
    void theClientGetsAKeyForTheAppItAskedFor() throws Exception {
        byte[] request =
                UnknownFieldSet.newBuilder()
                        .addField(
                                7,
                                UnknownFieldSet.Field.newBuilder()
                                        .addLengthDelimited(ByteString.copyFromUtf8("csc"))
                                        .build())
                        .addField(3, UnknownFieldSet.Field.newBuilder().addVarint(2).build())
                        .build()
                        .toByteArray();
        var rsp = GetAuthkeyRsp.parseFrom(new PacketGetAuthkeyRsp(request).getData());
        assertEquals(0, rsp.getRetcode());
        assertEquals("csc", rsp.getAuthAppid());
        assertFalse(rsp.getAuthkey().isEmpty());
    }

    @Test
    void anUnreadableRequestStillGetsAKey() throws Exception {
        var rsp =
                GetAuthkeyRsp.parseFrom(
                        new PacketGetAuthkeyRsp(new byte[] {(byte) 0xff}).getData());
        assertEquals(0, rsp.getRetcode());
        assertEquals("", rsp.getAuthAppid());
    }
}
