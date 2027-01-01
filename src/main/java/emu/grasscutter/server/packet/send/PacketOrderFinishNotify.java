package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.ItemParamOuterClass.ItemParam;
import emu.grasscutter.net.proto.OrderFinishNotifyOuterClass.OrderFinishNotify;
import java.util.concurrent.atomic.AtomicInteger;

public class PacketOrderFinishNotify extends BasePacket {
    /** Starts with the time, so that it goes on after a restart while a client is still running. */
    private static final AtomicInteger LAST_ORDER =
            new AtomicInteger((int) (System.currentTimeMillis() / 1000));

    /** The client shows each order number only once, without a number only the first purchase. */
    public PacketOrderFinishNotify(String productId, ItemParam item, int remainDays) {
        super(PacketOpcodes.OrderFinishNotify);
        this.setData(
                OrderFinishNotify.newBuilder()
                        .setOrderId(LAST_ORDER.incrementAndGet())
                        .setProductId(productId)
                        .addItemList(item)
                        .setCardProductRemainDays(remainDays));
    }
}
