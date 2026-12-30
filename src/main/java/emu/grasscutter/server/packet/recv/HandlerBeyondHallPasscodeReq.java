package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallList.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** The visitor typed the password of a hall. */
@Opcodes(PacketOpcodes._BeyondHallPasscodeReq)
public final class HandlerBeyondHallPasscodeReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondHallPasscodeReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        long guid = request.getHallGuid();
        var result = BeyondHallSystem.joinHall(session.getPlayer(), guid, request.getPasscode());
        var packet = new BasePacket(PacketOpcodes._BeyondHallPasscodeRsp, sequence);
        packet.setData(
                _BeyondHallPasscodeRsp.newBuilder()
                        .setHallGuid(guid)
                        .setRetcode(result.getNumber()));
        session.send(packet);
        if (result == Retcode.RET_HALL_INCORRECT_PASSCODE) return;
        // Everything else ends the attempt to join.
        var joined = new BasePacket(PacketOpcodes._BeyondJoinHallRsp);
        joined.setData(
                _BeyondJoinHallRsp.newBuilder().setHallGuid(guid).setRetcode(result.getNumber()));
        session.send(joined);
    }
}
