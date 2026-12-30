package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondRandomCostumeReqOuterClass.BeyondRandomCostumeReq;
import emu.grasscutter.net.proto.BeyondRandomCostumeRspOuterClass.BeyondRandomCostumeRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** Outfit screen: a random outfit plan in every Wonderland. */
@Opcodes(PacketOpcodes.BeyondRandomCostumeReq)
public final class HandlerBeyondRandomCostumeReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = BeyondRandomCostumeReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var player = session.getPlayer();
        player.getBeyondInventory().setRandomOutfit(request.getIsRandom());
        player.save();
        var packet = new BasePacket(PacketOpcodes.BeyondRandomCostumeRsp, sequence);
        packet.setData(
                BeyondRandomCostumeRsp.newBuilder()
                        .setIsRandom(request.getIsRandom()));
        session.send(packet);
    }
}
