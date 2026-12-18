package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondAvatarSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondCreateAvatarCommonCheckReqOuterClass.BeyondCreateAvatarCommonCheckReq;
import emu.grasscutter.net.proto.BeyondCreateAvatarCommonCheckRspOuterClass.BeyondCreateAvatarCommonCheckRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** "Start" in Miliastra Wonderland: the client asks whether the chosen body may be created. */
@Opcodes(PacketOpcodes.BeyondCreateAvatarCommonCheckReq)
public final class HandlerBeyondCreateAvatarCommonCheckReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = BeyondCreateAvatarCommonCheckReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var result = BeyondAvatarSystem.checkCreate(request.getAvatarId());
        var packet = new BasePacket(PacketOpcodes.BeyondCreateAvatarCommonCheckRsp, sequence);
        packet.setData(
                BeyondCreateAvatarCommonCheckRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setAvatarId(request.getAvatarId()));
        session.send(packet);
    }
}
