package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondEditorFiles;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel._BeyondTrialUploadRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** A test play in the editor: the game asks where to send its level. */
@Opcodes(PacketOpcodes._BeyondTrialUploadReq)
public final class HandlerBeyondTrialUploadReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondTrialUploadRsp, sequence);
        packet.setData(
                _BeyondTrialUploadRsp.newBuilder()
                        .setUrl(BeyondEditorFiles.open(session.getPlayer().getUid(), BeyondEditorFiles.Kind.TRIAL)));
        session.send(packet);
    }
}
