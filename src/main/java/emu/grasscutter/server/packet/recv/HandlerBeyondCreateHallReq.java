package emu.grasscutter.server.packet.recv;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.game.beyond.PrivateHall;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondCreateHallReq._BeyondCreateHallReq;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketBeyondCreateHallRsp;
import emu.grasscutter.server.packet.send.PacketBeyondHallDataNotify;

/** Creates a hall from the collection. Self-made templates do not exist here. */
@Opcodes(PacketOpcodes._BeyondCreateHallReq)
public final class HandlerBeyondCreateHallReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondCreateHallReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var player = session.getPlayer();
        Retcode result;
        try {
            result =
                    BeyondHallSystem.createHall(
                            player,
                            new PrivateHall(
                                    request.getJKMAIAOEMCL(),
                                    request.getCreateHallDescription(),
                                    request.getHallTagIdListList(),
                                    request.getAuthMode(),
                                    request.getHallPasscode()));
        } catch (RuntimeException error) {
            Grasscutter.getLogger()
                    .error("Creating a hall failed for {}", player.getUid(), error);
            result = Retcode.RET_HALL_JOIN_SCENE_FAIL;
        }
        long guid =
                result == Retcode.RET_SUCC ? PacketBeyondHallDataNotify.hallGuid(player) : 0L;
        session.send(new PacketBeyondCreateHallRsp(guid, result.getNumber(), sequence));
    }
}
