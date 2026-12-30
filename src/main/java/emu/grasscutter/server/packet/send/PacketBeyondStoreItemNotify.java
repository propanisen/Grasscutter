package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.ItemOuterClass.Item;
import emu.grasscutter.net.proto.StoreItemChangeNotifyOuterClass.StoreItemChangeNotify;
import emu.grasscutter.net.proto.StoreItemDelNotifyOuterClass.StoreItemDelNotify;
import emu.grasscutter.net.proto.StoreTypeOuterClass.StoreType;
import java.util.List;

/** The Miliastra materials in the ordinary inventory of the game. */
public final class PacketBeyondStoreItemNotify extends BasePacket {
    private PacketBeyondStoreItemNotify(int opcode) {
        super(opcode);
    }

    public PacketBeyondStoreItemNotify(List<Item> items) {
        this(PacketOpcodes.StoreItemChangeNotify);
        setData(
                StoreItemChangeNotify.newBuilder()
                        .setStoreType(StoreType.StoreType_STORE_PACK)
                        .addAllItemList(items));
    }

    /** The message that takes used up materials away. */
    public static PacketBeyondStoreItemNotify removed(List<Long> guids) {
        var packet = new PacketBeyondStoreItemNotify(PacketOpcodes.StoreItemDelNotify);
        packet.setData(
                StoreItemDelNotify.newBuilder()
                        .setStoreType(StoreType.StoreType_STORE_PACK)
                        .addAllGuidList(guids));
        return packet;
    }
}
