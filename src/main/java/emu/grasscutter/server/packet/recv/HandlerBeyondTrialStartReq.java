package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondEditorSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel._BeyondTrialStartRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** The level of the editor has been uploaded, the test play may begin. */
@Opcodes(PacketOpcodes._BeyondTrialStartReq)
public final class HandlerBeyondTrialStartReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var result = BeyondEditorSystem.checkTrial(session.getPlayer());
        var packet = new BasePacket(PacketOpcodes._BeyondTrialStartRsp, sequence);
        packet.setData(_BeyondTrialStartRsp.newBuilder().setRetcode(result.getNumber()));
        session.send(packet);
        if (result == Retcode.RET_SUCC) BeyondEditorSystem.startTrial(session.getPlayer());
    }
}
