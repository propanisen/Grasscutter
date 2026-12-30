package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** The game wants to know a Wonderland, for example for the table at its end. */
@Opcodes(PacketOpcodes._BeyondLevelBriefReq)
public final class HandlerBeyondLevelBriefReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondLevelBriefReq.parseFrom(payload);
        var answer =
                _BeyondLevelBriefRsp.newBuilder()
                        .setGuid(request.getGuid())
                        .setReason(request.getReason());
        WonderlandLevels.get(request.getGuid())
                .or(() -> BeyondBuildSystem.draft(request.getGuid()))
                .ifPresentOrElse(
                        level ->
                                answer.setStatus(HandlerBeyondLevelPageReq.PUBLISHED)
                                        .setUnknown3(HandlerBeyondLevelPageReq.PARTS_5)
                                        .setUnknown7(HandlerBeyondLevelPageReq.PARTS_11)
                                        .setPublishTime((int) level.publishTime())
                                        .setRules(HandlerBeyondLevelPageReq.rules(level)),
                        () -> answer.setRetcode(Retcode.RET_FAIL_VALUE));
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondLevelBriefRsp, sequence);
        packet.setData(answer);
        session.send(packet);
    }
}
