package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** An uploaded level is deleted. A published one has to be taken back first. */
@Opcodes(PacketOpcodes._BeyondLevelDeleteReq)
public final class HandlerBeyondLevelDeleteReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var request = _BeyondLevelDeleteReq.parseFrom(payload);
        long guid = request.getGuid();
        boolean done = BeyondEditorLevels.delete(session.getPlayer(), guid);
        var packet = new BasePacket(PacketOpcodes._BeyondLevelDeleteRsp, sequence);
        packet.setData(
                _BeyondLevelDeleteRsp.newBuilder()
                        .setGuid(guid)
                        .setRetcode(done ? Retcode.RET_SUCC_VALUE : Retcode.RET_FAIL_VALUE));
        session.send(packet);
    }
}
