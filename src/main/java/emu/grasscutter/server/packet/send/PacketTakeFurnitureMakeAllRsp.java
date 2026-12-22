package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.FurnitureMakeDataOuterClass.FurnitureMakeData;
import emu.grasscutter.net.proto.FurnitureMakeSlotOuterClass.FurnitureMakeSlot;
import emu.grasscutter.net.proto.ItemParamOuterClass.ItemParam;
import emu.grasscutter.net.proto.TakeFurnitureMakeAllRspOuterClass.TakeFurnitureMakeAllRsp;
import java.util.List;

public class PacketTakeFurnitureMakeAllRsp extends BasePacket {

    public PacketTakeFurnitureMakeAllRsp(
            int retcode, List<Integer> makeIds, List<ItemParam> output, List<FurnitureMakeData> slots) {
        super(PacketOpcodes._TakeFurnitureMakeAllRsp);

        this.setData(
                TakeFurnitureMakeAllRsp.newBuilder()
                        .setRetcode(retcode)
                        .addAllMakeIdList(makeIds)
                        .addAllOutputItemList(output)
                        .setFurnitureMakeSlot(
                                FurnitureMakeSlot.newBuilder().addAllFurnitureMakeDataList(slots))
                        .build());
    }
}
