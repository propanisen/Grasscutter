package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.city.TribalReputationManager;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.ItemParamOuterClass.ItemParam;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.TakeTribalReputationExploreRewardReqOuterClass.TakeTribalReputationExploreRewardReq;
import emu.grasscutter.net.proto.TakeTribalReputationExploreRewardRspOuterClass.TakeTribalReputationExploreRewardRsp;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.TakeTribalReputationExploreRewardReq)
public class HandlerTakeTribalReputationExploreRewardReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = TakeTribalReputationExploreRewardReq.parseFrom(payload);
        var ids = req.getExploreIdListList();
        var items =
                new TribalReputationManager(session.getPlayer())
                        .takeExploreRewards(req.getTribeId(), ids);
        var rsp =
                TakeTribalReputationExploreRewardRsp.newBuilder()
                        .setTribeId(req.getTribeId())
                        .addAllExploreIdList(ids);
        if (items.isEmpty()) rsp.setRetcode(Retcode.RET_FAIL_VALUE);
        for (var item : items)
            rsp.addItemList(
                    ItemParam.newBuilder().setItemId(item.getItemId()).setCount(item.getCount()));
        var packet = new BasePacket(PacketOpcodes.TakeTribalReputationExploreRewardRsp);
        packet.setData(rsp);
        session.send(packet);
    }
}
