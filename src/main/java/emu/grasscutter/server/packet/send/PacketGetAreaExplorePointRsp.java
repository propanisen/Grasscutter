package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.city.Exploration;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetAreaExplorePointRspOuterClass.GetAreaExplorePointRsp;
import java.util.List;

public class PacketGetAreaExplorePointRsp extends BasePacket {

    /** The exploration points of each area; the client makes the percentage on the map of them. */
    public PacketGetAreaExplorePointRsp(Player player, List<Integer> areaIds) {
        super(PacketOpcodes.GetAreaExplorePointRsp);

        GetAreaExplorePointRsp.Builder p =
                GetAreaExplorePointRsp.newBuilder().addAllAreaIdList(areaIds);
        var found = Exploration.found(player);
        areaIds.forEach(area -> p.addExplorePointList(Exploration.mapPoints(found, area)));

        this.setData(p);
    }
}
