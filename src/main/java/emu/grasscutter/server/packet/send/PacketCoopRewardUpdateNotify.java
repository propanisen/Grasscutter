package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.CoopRewardOuterClass.CoopReward;
import emu.grasscutter.net.proto.CoopRewardUpdateNotifyOuterClass.CoopRewardUpdateNotify;
import java.util.List;

public class PacketCoopRewardUpdateNotify extends BasePacket {

    public PacketCoopRewardUpdateNotify(List<CoopReward> rewards) {
        super(PacketOpcodes.CoopRewardUpdateNotify);

        this.setData(CoopRewardUpdateNotify.newBuilder().addAllRewardList(rewards));
    }
}
