package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondGachaCatalog;
import emu.grasscutter.game.beyond.BeyondGachaSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondGachaWishReq._BeyondGachaWishReq;
import emu.grasscutter.net.proto.BeyondGachaWishRsp._BeyondGachaWishRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** Standard Miliastra wish: choose the outfit catalogue that comes next. */
@Opcodes(PacketOpcodes._BeyondGachaWishReq)
public final class HandlerBeyondGachaWishReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondGachaWishReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var player = session.getPlayer();
        var result =
                BeyondGachaSystem.chooseCatalogue(
                        player, request.getScheduleId(), request.getWishItemId());
        int chosen = player.getBeyondInventory().getWishedCatalogue();
        var packet = new BasePacket(PacketOpcodes._BeyondGachaWishRsp, sequence);
        packet.setData(
                _BeyondGachaWishRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setScheduleId(request.getScheduleId())
                        .setBeyondGachaType(request.getBeyondGachaType())
                        .setWishItemId(chosen)
                        .setWishInfo(BeyondGachaCatalog.wishInfo(chosen)));
        session.send(packet);
    }
}
