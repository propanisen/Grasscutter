package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondEditorSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel._BeyondEditorLeaveRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** The way out in the menu of the editor. */
@Opcodes(PacketOpcodes._BeyondEditorLeaveReq)
public final class HandlerBeyondEditorLeaveReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondEditorLeaveRsp, sequence);
        packet.setData(_BeyondEditorLeaveRsp.newBuilder());
        session.send(packet);
        BeyondEditorSystem.leave(session.getPlayer());
    }
}
