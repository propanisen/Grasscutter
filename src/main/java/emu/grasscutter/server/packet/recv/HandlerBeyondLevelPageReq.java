package emu.grasscutter.server.packet.recv;

import com.google.protobuf.ByteString;
import emu.grasscutter.game.beyond.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** The player opened the page of a Wonderland. Name and pictures come from the web service. */
@Opcodes(PacketOpcodes._BeyondLevelPageReq)
public final class HandlerBeyondLevelPageReq extends PacketHandler {
    static final int PUBLISHED = 3;

    private static final _BeyondLevelPagePart EMPTY = _BeyondLevelPagePart.getDefaultInstance();
    private static final ByteString NOTHING = ByteString.EMPTY;
    static final _BeyondLevelPagePart PARTS_5 =
            _BeyondLevelPagePart.newBuilder()
                    .setPart3(NOTHING)
                    .setPart4(NOTHING)
                    .setPart5(NOTHING)
                    .build();
    static final _BeyondLevelPagePart PARTS_11 =
            PARTS_5.toBuilder().setPart1(NOTHING).setPart2(NOTHING).build();

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondLevelPageReq.parseFrom(payload);
        var answer =
                _BeyondLevelPageRsp.newBuilder()
                        .setGuid(request.getGuid())
                        .setPlayerUid(request.getPlayerUid())
                        .setType(request.getType());
        WonderlandLevels.get(request.getGuid())
                .ifPresentOrElse(
                        level ->
                                answer.setStatus(PUBLISHED)
                                        .setUnknown5(PARTS_5)
                                        .setUnknown11(PARTS_11)
                                        .setUnknown13(EMPTY)
                                        .setLevel(
                                                _BeyondLevelInfo.newBuilder()
                                                        .setGuid(level.guid()))
                                        .setPublishTime((int) level.publishTime())
                                        .setRules(rules(level)),
                        () -> answer.setRetcode(Retcode.RET_FAIL_VALUE));
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondLevelPageRsp, sequence);
        packet.setData(answer);
        session.send(packet);
    }

    /** One player. With other values in the unknown fields the page only lets teams start. */
    static _BeyondLevelRules rules(WonderlandLevel level) {
        var team = _BeyondLevelTeam.newBuilder().setId(1).setMinPlayers(1).addPlayerIndexList(1);
        return _BeyondLevelRules.newBuilder()
                .setMaxPlayers(1)
                .setShownVersion(99 + level.version())
                .setUnknown8(1)
                .setUnknown9(1)
                .setTeams(_BeyondLevelTeams.newBuilder().addTeamList(team))
                .setUnknown11(EMPTY)
                .setUnknown12(EMPTY)
                .setUnknown14(EMPTY)
                .build();
    }
}
