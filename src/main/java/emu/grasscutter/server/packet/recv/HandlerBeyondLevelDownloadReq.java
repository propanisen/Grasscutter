package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.http.handlers.MiliastraWebHandler;

/** The builder saves an uploaded level as a file, to go on with it or to give it to others. */
@Opcodes(PacketOpcodes._BeyondLevelDownloadReq)
public final class HandlerBeyondLevelDownloadReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        long guid = _BeyondLevelDownloadReq.parseFrom(payload).getGuid();
        int uid = session.getPlayer().getUid();
        var answer = _BeyondLevelDownloadRsp.newBuilder().setGuid(guid);
        var level = BeyondEditorLevels.own(uid, guid);
        var project = level.flatMap(own -> BeyondEditorLevels.project(guid));
        if (project.isEmpty()) answer.setRetcode(Retcode.RET_FAIL_VALUE);
        else
            answer.setUrl(
                            MiliastraWebHandler.address(session.getAddress())
                                    + BeyondEditorFiles.offer(uid, project.get()))
                    .setVersion(level.get().version());
        var packet = new BasePacket(PacketOpcodes._BeyondLevelDownloadRsp, sequence);
        packet.setData(answer);
        session.send(packet);
    }
}
