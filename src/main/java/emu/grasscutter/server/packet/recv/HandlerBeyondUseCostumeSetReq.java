package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondOutfitPlans;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondUseCostumeSetReqOuterClass.BeyondUseCostumeSetReq;
import emu.grasscutter.net.proto.BeyondUseCostumeSetRspOuterClass.BeyondUseCostumeSetRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketBeyondAvatarAppearanceNotify;

/** Outfit screen: wear another outfit plan. */
@Opcodes(PacketOpcodes.BeyondUseCostumeSetReq)
public final class HandlerBeyondUseCostumeSetReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = BeyondUseCostumeSetReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var player = session.getPlayer();
        var avatar = player.getAvatars().getAvatarByGuid(request.getAvatarGuid());
        var result =
                avatar == null
                        ? Retcode.RET_CAN_NOT_FIND_AVATAR
                        : BeyondOutfitPlans.use(player, avatar, request.getCostumeSetIndex());
        var packet = new BasePacket(PacketOpcodes.BeyondUseCostumeSetRsp, sequence);
        packet.setData(
                BeyondUseCostumeSetRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setAvatarGuid(request.getAvatarGuid())
                        .setCostumeSetIndex(request.getCostumeSetIndex())
                        .setBCJKJCHGCHE(request.getBCJKJCHGCHE()));
        if (result == Retcode.RET_SUCC)
            PacketBeyondAvatarAppearanceNotify.broadcast(player, avatar);
        session.send(packet);
    }
}
