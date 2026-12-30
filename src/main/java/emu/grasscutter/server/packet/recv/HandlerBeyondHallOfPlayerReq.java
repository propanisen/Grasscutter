package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallList.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketBeyondHallDataNotify;

/** The hall another player opened and is in right now. */
@Opcodes(PacketOpcodes._BeyondHallOfPlayerReq)
public final class HandlerBeyondHallOfPlayerReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondHallOfPlayerReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondHallOfPlayerRsp, sequence);
        var player = session.getPlayer();
        var target = session.getServer().getPlayerByUid(request.getTargetUid());
        var response =
                _BeyondHallOfPlayerRsp.newBuilder()
                        .setSourceUid(player.getUid())
                        .setTargetUid(request.getTargetUid());
        if (target != null && BeyondHallSystem.ownHall(target) != null)
            response.setHallGuid(PacketBeyondHallDataNotify.hallGuid(target));
        else response.setRetcode(Retcode.RET_HALL_TARGET_NOT_IN_HALL_WORLD.getNumber());
        packet.setData(response);
        session.send(packet);
    }
}
