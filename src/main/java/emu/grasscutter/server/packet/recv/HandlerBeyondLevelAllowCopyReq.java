package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketBeyondArchiveNotify;

/** Whether other players may copy a level. */
@Opcodes(PacketOpcodes._BeyondLevelAllowCopyReq)
public final class HandlerBeyondLevelAllowCopyReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var request = _BeyondLevelAllowCopyReq.parseFrom(payload);
        long guid = request.getGuid();
        boolean done = BeyondEditorLevels.allowCopy(session.getPlayer(), guid, request.getAllowCopy());
        var packet = new BasePacket(PacketOpcodes._BeyondLevelAllowCopyRsp, sequence);
        packet.setData(
                _BeyondLevelAllowCopyRsp.newBuilder()
                        .setGuid(guid)
                        .setRetcode(done ? Retcode.RET_SUCC_VALUE : Retcode.RET_FAIL_VALUE));
        session.send(packet);
        if (done) WonderlandLevels.get(guid).map(PacketBeyondArchiveNotify::new).ifPresent(session::send);
    }
}
