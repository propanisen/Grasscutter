package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.FurnitureMakeSlotUnlockRspOuterClass.FurnitureMakeSlotUnlockRsp;

public class PacketFurnitureMakeSlotUnlockRsp extends BasePacket {

    public PacketFurnitureMakeSlotUnlockRsp(int retcode, int slotNum) {
        super(PacketOpcodes._FurnitureMakeSlotUnlockRsp);

        this.setData(
                FurnitureMakeSlotUnlockRsp.newBuilder()
                        .setRetcode(retcode)
                        .setFurnitureMakeSlotNum(slotNum)
                        .build());
    }
}
