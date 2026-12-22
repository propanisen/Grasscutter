package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.FurnitureMakeDataOuterClass.FurnitureMakeData;
import emu.grasscutter.net.proto.FurnitureMakeSlotOuterClass.FurnitureMakeSlot;
import emu.grasscutter.net.proto.FurnitureMakeCancelRspOuterClass.FurnitureMakeCancelRsp;
import java.util.List;

public class PacketFurnitureMakeCancelRsp extends BasePacket {

    public PacketFurnitureMakeCancelRsp(
            int retcode, int makeId, List<FurnitureMakeData> slots) {
        super(PacketOpcodes.FurnitureMakeCancelRsp);

        this.setData(
                FurnitureMakeCancelRsp.newBuilder()
                        .setRetcode(retcode)
                        .setMakeId(makeId)
                        .setFurnitureMakeSlot(
                                FurnitureMakeSlot.newBuilder().addAllFurnitureMakeDataList(slots))
                        .build());
    }
}
