package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.http.handlers.MiliastraWebHandler;

/** The upload button of the editor: the game asks where to send the files of the level. */
@Opcodes(PacketOpcodes._BeyondLevelUploadReq)
public final class HandlerBeyondLevelUploadReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var request = _BeyondLevelUploadReq.parseFrom(payload);
        var player = session.getPlayer();
        var answer = _BeyondLevelUploadRsp.newBuilder().setLocalId(request.getLocalId());
        long guid = BeyondEditorLevels.begin(player, request.getGuid());
        if (guid == 0) answer.setRetcode(Retcode.RET_FAIL_VALUE);
        else
            answer.setGuid(guid)
                    .setVersion(1)
                    .setLevelUrl(
                            BeyondEditorFiles.open(player.getUid(), BeyondEditorFiles.Kind.LEVEL))
                    .setProjectUrl(
                            MiliastraWebHandler.address(session.getAddress())
                                    + BeyondEditorFiles.open(
                                            player.getUid(), BeyondEditorFiles.Kind.PROJECT));
        var packet = new BasePacket(PacketOpcodes._BeyondLevelUploadRsp, sequence);
        packet.setData(answer);
        session.send(packet);
    }
}
