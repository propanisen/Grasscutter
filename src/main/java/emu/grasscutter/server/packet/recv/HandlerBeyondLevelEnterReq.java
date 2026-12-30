package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondLevelSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** "Start" on the page of a Wonderland, after its file was loaded. */
@Opcodes(PacketOpcodes._BeyondLevelEnterReq)
public final class HandlerBeyondLevelEnterReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondLevelEnterReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondLevelEnterRsp, sequence);
        packet.setData(
                _BeyondLevelEnterRsp.newBuilder()
                        .setGuid(request.getGuid())
                        .setVersion(request.getVersion())
                        .setRetcode(Retcode.RET_SUCC_VALUE));
        session.send(packet);
        BeyondLevelSystem.start(session.getPlayer(), request.getGuid());
    }
}
