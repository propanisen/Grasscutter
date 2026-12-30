package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketBeyondArchiveNotify;

/** "Publish" in the list of uploaded levels. */
@Opcodes(PacketOpcodes._BeyondLevelPublishReq)
public final class HandlerBeyondLevelPublishReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var request = _BeyondLevelPublishReq.parseFrom(payload);
        long guid = request.getGuid();
        boolean done = BeyondEditorLevels.publish(session.getPlayer(), guid);
        var packet = new BasePacket(PacketOpcodes._BeyondLevelPublishRsp, sequence);
        packet.setData(
                _BeyondLevelPublishRsp.newBuilder()
                        .setGuid(guid)
                        .setMode(request.getMode())
                        .setRetcode(done ? Retcode.RET_SUCC_VALUE : Retcode.RET_FAIL_VALUE));
        session.send(packet);
        if (done) WonderlandLevels.get(guid).map(PacketBeyondArchiveNotify::new).ifPresent(session::send);
    }
}
