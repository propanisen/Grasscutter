package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondGachaSystem;
import emu.grasscutter.game.beyond.BeyondInventorySystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondMakeCostumeReqOuterClass.BeyondMakeCostumeReq;
import emu.grasscutter.net.proto.BeyondMakeCostumeRspOuterClass.BeyondMakeCostumeRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** Make an outfit from a catalogue of the standard Miliastra wish. */
@Opcodes(PacketOpcodes.BeyondMakeCostumeReq)
public final class HandlerBeyondMakeCostumeReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = BeyondMakeCostumeReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var player = session.getPlayer();
        var result = BeyondGachaSystem.make(player, request.getDrawingId(), request.getOutfitId());
        if (result == Retcode.RET_SUCC) BeyondInventorySystem.sync(player);
        var packet = new BasePacket(PacketOpcodes.BeyondMakeCostumeRsp, sequence);
        packet.setData(
                BeyondMakeCostumeRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setDrawingId(request.getDrawingId())
                        .setOutfitId(request.getOutfitId()));
        session.send(packet);
    }
}
