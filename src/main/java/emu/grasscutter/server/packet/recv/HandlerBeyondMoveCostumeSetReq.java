package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondOutfitPlans;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondMoveCostumeSetReqOuterClass.BeyondMoveCostumeSetReq;
import emu.grasscutter.net.proto.BeyondMoveCostumeSetRspOuterClass.BeyondMoveCostumeSetRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketBeyondCostumeOrderNotify;

/** Outfit screen: move an outfit plan to another row. */
@Opcodes(PacketOpcodes.BeyondMoveCostumeSetReq)
public final class HandlerBeyondMoveCostumeSetReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = BeyondMoveCostumeSetReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var player = session.getPlayer();
        var avatar = player.getAvatars().getAvatarByGuid(request.getAvatarGuid());
        var result =
                avatar == null
                        ? Retcode.RET_CAN_NOT_FIND_AVATAR
                        : BeyondOutfitPlans.move(
                                player,
                                avatar,
                                request.getDIGALAFGCMB(),
                                request.getFKMLAADIGIB());
        var packet = new BasePacket(PacketOpcodes.BeyondMoveCostumeSetRsp, sequence);
        packet.setData(
                BeyondMoveCostumeSetRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setAvatarGuid(request.getAvatarGuid())
                        .setDIGALAFGCMB(request.getDIGALAFGCMB())
                        .setFKMLAADIGIB(request.getFKMLAADIGIB()));
        if (result == Retcode.RET_SUCC)
            session.send(new PacketBeyondCostumeOrderNotify(player, avatar));
        session.send(packet);
    }
}
