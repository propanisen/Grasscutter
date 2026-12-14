package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.AdjustWorldLevelRspOuterClass.AdjustWorldLevelRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;

public class PacketAdjustWorldLevelRsp extends BasePacket {
    /** No waiting time between changes: {@code cd_over_time} stays 0. */
    public PacketAdjustWorldLevelRsp(int worldLevel, boolean changed) {
        super(PacketOpcodes.AdjustWorldLevelRsp);
        this.setData(
                AdjustWorldLevelRsp.newBuilder()
                        .setRetcode(changed ? Retcode.RET_SUCC_VALUE : Retcode.RET_FAIL_VALUE)
                        .setAfterWorldLevel(worldLevel)
                        .build());
    }
}
