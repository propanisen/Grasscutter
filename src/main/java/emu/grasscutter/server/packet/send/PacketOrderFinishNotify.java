package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.ItemParamOuterClass.ItemParam;
import emu.grasscutter.net.proto.OrderFinishNotifyOuterClass.OrderFinishNotify;

public class PacketOrderFinishNotify extends BasePacket {
    public PacketOrderFinishNotify(String productId, ItemParam item, int remainDays) {
        super(PacketOpcodes.OrderFinishNotify);
        this.setData(
                OrderFinishNotify.newBuilder()
                        .setProductId(productId)
                        .addItemList(item)
                        .setCardProductRemainDays(remainDays));
    }
}
