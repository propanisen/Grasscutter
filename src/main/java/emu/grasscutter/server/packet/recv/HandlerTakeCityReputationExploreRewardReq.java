package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.city.CityReputationManager;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.ItemParamOuterClass.ItemParam;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.TakeCityReputationExploreRewardReqOuterClass.TakeCityReputationExploreRewardReq;
import emu.grasscutter.net.proto.TakeCityReputationExploreRewardRspOuterClass.TakeCityReputationExploreRewardRsp;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.TakeCityReputationExploreRewardReq)
public class HandlerTakeCityReputationExploreRewardReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = TakeCityReputationExploreRewardReq.parseFrom(payload);
        var items = new CityReputationManager(session.getPlayer())
                .takeExploreRewards(req.getCityId(), req.getExploreIdListList());
        var rsp = TakeCityReputationExploreRewardRsp.newBuilder().setCityId(req.getCityId()).addAllExploreIdList(req.getExploreIdListList());
        if (items.isEmpty()) rsp.setRetcode(Retcode.RET_FAIL_VALUE);
        for (var item : items) {
            rsp.addItemList(
                    ItemParam.newBuilder().setItemId(item.getItemId()).setCount(item.getCount()));
        }
        var packet = new BasePacket(PacketOpcodes.TakeCityReputationExploreRewardRsp);
        packet.setData(rsp);
        session.send(packet);
    }
}
