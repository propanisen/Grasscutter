package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** Before a Wonderland starts, the game loads the file it is played from. */
@Opcodes(PacketOpcodes._BeyondLevelFileReq)
public final class HandlerBeyondLevelFileReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        long guid = _BeyondLevelFileReq.parseFrom(payload).getGuid();
        var answer =
                BeyondEditorTrial.file(session.getPlayer().getUid(), guid)
                        .or(() -> WonderlandLevels.get(guid).map(HandlerBeyondLevelFileReq::file))
                        .orElseGet(
                                () ->
                                        _BeyondLevelFileRsp.newBuilder()
                                                .setGuid(guid)
                                                .setRetcode(Retcode.RET_FAIL_VALUE));
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondLevelFileRsp, sequence);
        packet.setData(answer);
        session.send(packet);
    }

    private static _BeyondLevelFileRsp.Builder file(WonderlandLevel level) {
        return _BeyondLevelFileRsp.newBuilder()
                .setGuid(level.guid())
                .setVersion(level.version())
                .setUrl("/level/" + level.guid() + "/" + level.version())
                .setSize(BeyondLevelSystem.playFile(level).length);
    }
}
