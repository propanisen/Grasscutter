package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondOutfitPlans;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondRenameCostumeSetReqOuterClass.BeyondRenameCostumeSetReq;
import emu.grasscutter.net.proto.BeyondRenameCostumeSetRspOuterClass.BeyondRenameCostumeSetRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** Outfit screen: name an outfit plan. */
@Opcodes(PacketOpcodes.BeyondRenameCostumeSetReq)
public final class HandlerBeyondRenameCostumeSetReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = BeyondRenameCostumeSetReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var player = session.getPlayer();
        var avatar = player.getAvatars().getAvatarByGuid(request.getAvatarGuid());
        var result =
                avatar == null
                        ? Retcode.RET_CAN_NOT_FIND_AVATAR
                        : BeyondOutfitPlans.rename(
                                player,
                                avatar,
                                request.getCostumeSetIndex(),
                                request.getNewCostumeSetName());
        var packet = new BasePacket(PacketOpcodes.BeyondRenameCostumeSetRsp, sequence);
        packet.setData(
                BeyondRenameCostumeSetRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setAvatarGuid(request.getAvatarGuid())
                        .setCostumeSetIndex(request.getCostumeSetIndex())
                        .setNewCostumeSetName(request.getNewCostumeSetName()));
        session.send(packet);
    }
}
