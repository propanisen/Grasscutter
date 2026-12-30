package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondOutfitPlans;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondSetExpressionReqOuterClass.BeyondSetExpressionReq;
import emu.grasscutter.net.proto.BeyondSetExpressionRspOuterClass.BeyondSetExpressionRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** Outfit screen: the quick bar with emotes and poses. */
@Opcodes(PacketOpcodes.BeyondSetExpressionReq)
public final class HandlerBeyondSetExpressionReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = BeyondSetExpressionReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var player = session.getPlayer();
        var avatar = player.getAvatars().getAvatarByGuid(request.getAvatarGuid());
        var result =
                avatar == null
                        ? Retcode.RET_CAN_NOT_FIND_AVATAR
                        : BeyondOutfitPlans.setQuickBar(
                                player, avatar, request.getExpressionListList());
        var packet = new BasePacket(PacketOpcodes.BeyondSetExpressionRsp, sequence);
        packet.setData(
                BeyondSetExpressionRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setAvatarGuid(request.getAvatarGuid())
                        .addAllExpressionList(request.getExpressionListList()));
        session.send(packet);
    }
}
