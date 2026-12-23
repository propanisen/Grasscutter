package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.TakeCoopRewardRspOuterClass.TakeCoopRewardRsp;

public class PacketTakeCoopRewardRsp extends BasePacket {

    public PacketTakeCoopRewardRsp(int rewardConfigId, int retcode) {
        super(PacketOpcodes.TakeCoopRewardRsp);

        this.setData(TakeCoopRewardRsp.newBuilder().setRewardConfigId(rewardConfigId).setRetcode(retcode));
    }
}
