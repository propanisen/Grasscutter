package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondOutfitPlans;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondSaveCostumeReqOuterClass.BeyondSaveCostumeReq;
import emu.grasscutter.net.proto.BeyondSaveCostumeRspOuterClass.BeyondSaveCostumeRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketBeyondAvatarAppearanceNotify;
import emu.grasscutter.server.packet.send.PacketBeyondCostumeOrderNotify;
import emu.grasscutter.server.packet.send.PacketBeyondCostumeSetUpdateNotify;

@Opcodes(PacketOpcodes.BeyondSaveCostumeReq)
public final class HandlerBeyondSaveCostumeReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = BeyondSaveCostumeReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var player = session.getPlayer();
        var avatar = player.getAvatars().getAvatarByGuid(request.getAvatarGuid());
        var set = request.getCostumeSetDetail();
        var result =
                avatar == null
                        ? Retcode.RET_CAN_NOT_FIND_AVATAR
                        : BeyondOutfitPlans.save(player, avatar, set, request.getListPosition());
        var packet = new BasePacket(PacketOpcodes.BeyondSaveCostumeRsp, sequence);
        packet.setData(
                BeyondSaveCostumeRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setSaveRequestId(request.getSaveRequestId())
                        .setAvatarGuid(request.getAvatarGuid())
                        .setListPosition(request.getListPosition())
                        .setDataIndex(set.getDataIndex()));
        if (result == Retcode.RET_SUCC) {
            session.send(new PacketBeyondCostumeSetUpdateNotify(avatar, set));
            session.send(new PacketBeyondCostumeOrderNotify(player, avatar));
        }
        session.send(packet);
        if (result == Retcode.RET_SUCC
                && set.getDataIndex() == BeyondOutfitPlans.state(player, avatar).getCurrentPlan())
            PacketBeyondAvatarAppearanceNotify.broadcast(player, avatar);
    }
}
