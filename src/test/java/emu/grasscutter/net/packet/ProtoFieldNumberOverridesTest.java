package emu.grasscutter.net.packet;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import emu.grasscutter.net.proto.ForgeGetQueueDataRspOuterClass.ForgeGetQueueDataRsp;
import emu.grasscutter.net.proto.ForgeQueueDataOuterClass.ForgeQueueData;
import emu.grasscutter.net.proto.HomeResourceNotifyOuterClass.HomeResourceNotify;
import emu.grasscutter.net.proto.HomeResourceOuterClass.HomeResource;
import org.junit.jupiter.api.Test;

final class ProtoFieldNumberOverridesTest {
    @Test
    void rewritesNestedFieldsOnSendAndRestoresThemOnReceive() throws Exception {
        var descriptor = ProtoFieldNumberOverrides.findMessageDescriptor("ForgeQueueData");
        ProtoFieldNumberOverrides.setFieldNumber(descriptor, "unfinish_count", 5);
        try {
            var queueData = ForgeQueueData.newBuilder().setUnfinishCount(12).setQueueId(1).build();
            var response = ForgeGetQueueDataRsp.newBuilder().putForgeQueueMap(1, queueData).build();

            byte[] onWire =
                    ProtoFieldNumberOverrides.rewriteOutgoing(
                            PacketOpcodes.ForgeGetQueueDataRsp, response.toByteArray());
            var clientView = ForgeGetQueueDataRsp.parseFrom(onWire).getForgeQueueMapOrThrow(1);
            assertEquals(0, clientView.getUnfinishCount());
            assertTrue(clientView.getUnknownFields().hasField(5));

            byte[] restored =
                    ProtoFieldNumberOverrides.rewriteIncoming(
                            PacketOpcodes.ForgeGetQueueDataRsp, null, onWire);
            assertEquals(
                    12,
                    ForgeGetQueueDataRsp.parseFrom(restored)
                            .getForgeQueueMapOrThrow(1)
                            .getUnfinishCount());
            assertArrayEquals(
                    response.toByteArray(),
                    ProtoFieldNumberOverrides.toGeneratedFieldNumbers(
                            PacketOpcodes.ForgeGetQueueDataRsp, null, onWire));
        } finally {
            ProtoFieldNumberOverrides.clearFieldNumber(descriptor, "unfinish_count");
        }
    }

    @Test
    void swapsTwoFieldsThroughAFreeNumber() throws Exception {
        var message = ProtoFieldNumberOverrides.findMessageDescriptor("HomeResource");
        int limit = message.findFieldByName("store_limit").getNumber();
        int value = message.findFieldByName("store_value").getNumber();
        try {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> ProtoFieldNumberOverrides.setFieldNumber(message, "store_value", limit));
            ProtoFieldNumberOverrides.setFieldNumber(message, "store_limit", 900);
            ProtoFieldNumberOverrides.setFieldNumber(message, "store_value", limit);
            ProtoFieldNumberOverrides.setFieldNumber(message, "store_limit", value);

            var coin = HomeResource.newBuilder().setStoreLimit(300).setStoreValue(96).build();
            var notify = HomeResourceNotify.newBuilder().setHomeCoin(coin).build();
            byte[] onWire =
                    ProtoFieldNumberOverrides.rewriteOutgoing(
                            PacketOpcodes.HomeResourceNotify, notify.toByteArray());
            var clientView = HomeResourceNotify.parseFrom(onWire).getHomeCoin();
            assertEquals(96, clientView.getStoreLimit());
            assertEquals(300, clientView.getStoreValue());
            assertEquals(
                    coin,
                    HomeResourceNotify.parseFrom(
                                    ProtoFieldNumberOverrides.rewriteIncoming(
                                            PacketOpcodes.HomeResourceNotify, null, onWire))
                            .getHomeCoin());

            // Its own number is taken by the other field until that one moves away.
            assertThrows(
                    IllegalArgumentException.class,
                    () -> ProtoFieldNumberOverrides.clearFieldNumber(message, "store_limit"));
            ProtoFieldNumberOverrides.setFieldNumber(message, "store_value", 900);
            assertTrue(ProtoFieldNumberOverrides.clearFieldNumber(message, "store_limit"));
            assertTrue(ProtoFieldNumberOverrides.clearFieldNumber(message, "store_value"));
        } finally {
            for (int number : new int[] {901, 902}) {
                ProtoFieldNumberOverrides.setFieldNumber(
                        message, number == 901 ? "store_limit" : "store_value", number);
            }
            ProtoFieldNumberOverrides.clearFieldNumber(message, "store_limit");
            ProtoFieldNumberOverrides.clearFieldNumber(message, "store_value");
        }
    }

    @Test
    void resolvesNestedMessagesFromTheirProtoSource() {
        var descriptor =
                ProtoFieldNumberOverrides.findMessageDescriptor(
                        "ShopCardProduct.proto:ShopCardProduct.ResinCard");

        assertNotNull(descriptor);
        assertEquals("ResinCard", descriptor.getName());
        assertEquals("base_item_list", descriptor.findFieldByNumber(1).getName());
    }
}
