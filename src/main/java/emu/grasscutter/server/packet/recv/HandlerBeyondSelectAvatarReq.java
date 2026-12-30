package emu.grasscutter.server.packet.recv;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.beyond.BeyondAvatarSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondSelectAvatarReqOuterClass.BeyondSelectAvatarReq;
import emu.grasscutter.net.proto.BeyondSelectAvatarRspOuterClass.BeyondSelectAvatarRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.BeyondSelectAvatarReq)
public final class HandlerBeyondSelectAvatarReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = BeyondSelectAvatarReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        Retcode result;
        try {
            result = BeyondAvatarSystem.selectAvatar(session.getPlayer(), request.getAvatarGuid());
        } catch (RuntimeException error) {
            Grasscutter.getLogger()
                    .error(
                            "Beyond avatar selection failed for {}",
                            session.getPlayer().getUid(),
                            error);
            result = Retcode.RET_FAIL;
        }
        var packet = new BasePacket(PacketOpcodes.BeyondSelectAvatarRsp, sequence);
        packet.setData(
                BeyondSelectAvatarRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setAvatarGuid(session.getPlayer().getBeyondAvatarGuid()));
        session.send(packet);
    }
}
