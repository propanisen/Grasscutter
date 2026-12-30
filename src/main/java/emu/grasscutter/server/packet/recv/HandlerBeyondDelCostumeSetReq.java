package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondOutfitPlans;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondDelCostumeSetReqOuterClass.BeyondDelCostumeSetReq;
import emu.grasscutter.net.proto.BeyondDelCostumeSetRspOuterClass.BeyondDelCostumeSetRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** Outfit screen: delete an outfit plan. */
@Opcodes(PacketOpcodes.BeyondDelCostumeSetReq)
public final class HandlerBeyondDelCostumeSetReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = BeyondDelCostumeSetReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var player = session.getPlayer();
        var avatar = player.getAvatars().getAvatarByGuid(request.getAvatarGuid());
        var result =
                avatar == null
                        ? Retcode.RET_CAN_NOT_FIND_AVATAR
                        : BeyondOutfitPlans.delete(player, avatar, request.getCostumeSetIndex());
        var packet = new BasePacket(PacketOpcodes.BeyondDelCostumeSetRsp, sequence);
        packet.setData(
                BeyondDelCostumeSetRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setAvatarGuid(request.getAvatarGuid())
                        .setCostumeSetIndex(request.getCostumeSetIndex()));
        session.send(packet);
    }
}
