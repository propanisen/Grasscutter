package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketBeyondArchiveNotify;

/** A published level is taken back by its builder. */
@Opcodes(PacketOpcodes._BeyondLevelWithdrawReq)
public final class HandlerBeyondLevelWithdrawReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var request = _BeyondLevelWithdrawReq.parseFrom(payload);
        long guid = request.getGuid();
        boolean done = BeyondEditorLevels.withdraw(session.getPlayer(), guid);
        var packet = new BasePacket(PacketOpcodes._BeyondLevelWithdrawRsp, sequence);
        packet.setData(
                _BeyondLevelWithdrawRsp.newBuilder()
                        .setGuid(guid)
                        .setMode(request.getMode())
                        .setRetcode(done ? Retcode.RET_SUCC_VALUE : Retcode.RET_FAIL_VALUE));
        session.send(packet);
        if (done) WonderlandLevels.get(guid).map(PacketBeyondArchiveNotify::new).ifPresent(session::send);
    }
}
