package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondInventorySystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondExchange.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** Festive event cores for event cores. */
@Opcodes(PacketOpcodes._BeyondExchangeFestiveCoreReq)
public final class HandlerBeyondExchangeFestiveCoreReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondExchangeFestiveCoreReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondExchangeFestiveCoreRsp, sequence);
        var result =
                BeyondInventorySystem.exchangeForFestiveCores(
                        session.getPlayer(), request.getCoreCount());
        packet.setData(
                _BeyondExchangeFestiveCoreRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setCoreCount(request.getCoreCount()));
        session.send(packet);
    }
}
