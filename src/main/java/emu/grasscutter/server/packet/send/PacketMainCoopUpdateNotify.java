package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.MainCoopOuterClass.MainCoop;
import emu.grasscutter.net.proto.MainCoopUpdateNotifyOuterClass.MainCoopUpdateNotify;
import java.util.List;

public class PacketMainCoopUpdateNotify extends BasePacket {

    public PacketMainCoopUpdateNotify(MainCoop mainCoop) {
        this(List.of(mainCoop));
    }

    public PacketMainCoopUpdateNotify(List<MainCoop> mainCoops) {
        super(PacketOpcodes.MainCoopUpdateNotify);

        this.setData(MainCoopUpdateNotify.newBuilder().addAllMainCoopList(mainCoops));
    }
}
