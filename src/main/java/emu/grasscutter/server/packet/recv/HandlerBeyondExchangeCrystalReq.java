package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondInventorySystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondExchange.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** Spectral crystals for event cores. */
@Opcodes(PacketOpcodes._BeyondExchangeCrystalReq)
public final class HandlerBeyondExchangeCrystalReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondExchangeCrystalReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondExchangeCrystalRsp, sequence);
        var result =
                BeyondInventorySystem.exchangeForCrystals(
                        session.getPlayer(), request.getCrystalCount(), request.getCoreCount());
        packet.setData(
                _BeyondExchangeCrystalRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setCrystalCount(request.getCrystalCount())
                        .setCoreCount(request.getCoreCount()));
        session.send(packet);
    }
}
