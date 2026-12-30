package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondEditorSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel._BeyondEditorEnterRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** "Edit" or a new level in "My Miliastra Wonderland". */
@Opcodes(PacketOpcodes._BeyondEditorEnterReq)
public final class HandlerBeyondEditorEnterReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var result = BeyondEditorSystem.check(session.getPlayer());
        var packet = new BasePacket(PacketOpcodes._BeyondEditorEnterRsp, sequence);
        packet.setData(_BeyondEditorEnterRsp.newBuilder().setRetcode(result.getNumber()));
        session.send(packet);
        if (result == Retcode.RET_SUCC) BeyondEditorSystem.enter(session.getPlayer());
    }
}
