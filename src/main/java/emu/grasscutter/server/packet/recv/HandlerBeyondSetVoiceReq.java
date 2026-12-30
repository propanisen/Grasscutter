package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondOutfitPlans;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondSetVoiceReqOuterClass.BeyondSetVoiceReq;
import emu.grasscutter.net.proto.BeyondSetVoiceRspOuterClass.BeyondSetVoiceRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** Outfit screen: the voice of a figure. */
@Opcodes(PacketOpcodes.BeyondSetVoiceReq)
public final class HandlerBeyondSetVoiceReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = BeyondSetVoiceReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var player = session.getPlayer();
        var avatar = player.getAvatars().getAvatarById(request.getAvatarId());
        var result = BeyondOutfitPlans.setVoice(player, avatar, request.getVoiceId());
        var packet = new BasePacket(PacketOpcodes.BeyondSetVoiceRsp, sequence);
        packet.setData(
                BeyondSetVoiceRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setAvatarId(request.getAvatarId())
                        .setVoiceId(request.getVoiceId()));
        session.send(packet);
    }
}
