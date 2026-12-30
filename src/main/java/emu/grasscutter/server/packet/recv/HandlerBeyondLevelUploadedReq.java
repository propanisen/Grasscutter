package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** The files of a level have been sent, it can now be published. */
@Opcodes(PacketOpcodes._BeyondLevelUploadedReq)
public final class HandlerBeyondLevelUploadedReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var request = _BeyondLevelUploadedReq.parseFrom(payload);
        var answer =
                _BeyondLevelUploadedRsp.newBuilder()
                        .setLocalId(request.getLocalId())
                        .setGuid(request.getGuid());
        if (BeyondEditorLevels.finish(session.getPlayer(), request.getGuid()))
            WonderlandLevels.get(request.getGuid())
                    .map(BeyondEditorLevels::archive)
                    .ifPresent(answer::setArchive);
        else answer.setRetcode(Retcode.RET_FAIL_VALUE);
        var packet = new BasePacket(PacketOpcodes._BeyondLevelUploadedRsp, sequence);
        packet.setData(answer);
        session.send(packet);
    }
}
