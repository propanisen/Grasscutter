package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.home.HomeWorld;
import emu.grasscutter.game.world.World;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.PropValueOuterClass.PropValue;
import emu.grasscutter.net.proto.WorldDataNotifyOuterClass.WorldDataNotify;

public class PacketWorldDataNotify extends BasePacket {

    public PacketWorldDataNotify(World world) {
        super(PacketOpcodes.WorldDataNotify);

        int worldLevel = world.getWorldLevel();
        // A home counts as co-op for the client only while a guest is inside. Otherwise the client
        // warns the owner as a co-op host on every teleport out of the teapot.
        boolean coop =
                world instanceof HomeWorld home ? home.hasGuests() : world.isMultiplayer();
        int isMp = coop ? 1 : 0;

        WorldDataNotify proto =
                WorldDataNotify.newBuilder()
                        .putWorldPropMap(
                                1,
                                PropValue.newBuilder()
                                        .setType(1)
                                        .setIval(worldLevel)
                                        .setVal(worldLevel)
                                        .build())
                        .putWorldPropMap(
                                2,
                                PropValue.newBuilder()
                                        .setType(2)
                                        .setIval(isMp)
                                        .setVal(isMp)
                                        .build())
                        .build();

        this.setData(proto);
    }
}
