package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondGachaCatalog;
import emu.grasscutter.game.beyond.BeyondGachaSystem;
import emu.grasscutter.game.beyond.BeyondInventorySystem;
import emu.grasscutter.net.proto.BeyondGachaItem._BeyondGachaItem;
import emu.grasscutter.net.proto.BeyondGachaTypeStateOuterClass.BeyondGachaTypeState;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondDoGachaReq._BeyondDoGachaReq;
import emu.grasscutter.net.proto.BeyondDoGachaRsp._BeyondDoGachaRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import java.util.ArrayList;

/** The wishes of the Miliastra merchant. */
@Opcodes(PacketOpcodes._BeyondDoGachaReq)
public final class HandlerBeyondDoGachaReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondDoGachaReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var player = session.getPlayer();
        boolean known =
                BeyondGachaCatalog.banners().stream()
                        .anyMatch(banner ->
                                banner.getScheduleId() == request.getScheduleId()
                                        && banner.getBeyondGachaType()
                                                == request.getBeyondGachaType());
        var prizes = new ArrayList<_BeyondGachaItem>();
        Retcode result =
                !known
                        ? Retcode.RET_BEYOND_GACHA_SCHEDULE_INVALID
                        : request.getVerifyCode() != BeyondGachaCatalog.VERIFY_CODE
                                ? Retcode.RET_BEYOND_GACHA_VERIFY_CODE_NOT_MATCH
                                // Wishing for a friend is not supported.
                                : request.getGiftTargetUid() != 0
                                        ? Retcode.RET_BEYOND_GACHA_GIFT_BLOCKED
                                        : BeyondGachaSystem.wish(
                                        player,
                                        request.getScheduleId(),
                                        request.getGachaTimes(),
                                        prizes);
        if (result == Retcode.RET_SUCC) BeyondInventorySystem.sync(player);
        var packet = new BasePacket(PacketOpcodes._BeyondDoGachaRsp, sequence);
        var response =
                _BeyondDoGachaRsp.newBuilder()
                        .setBeyondGachaType(request.getBeyondGachaType())
                        .setScheduleId(request.getScheduleId())
                        .setGachaTimes(request.getGachaTimes())
                        .setNewVerifyCode(BeyondGachaCatalog.VERIFY_CODE)
                        .setGiftTargetUid(request.getGiftTargetUid())
                        .setGachaTypeState(
                                BeyondGachaTypeState.newBuilder()
                                        .setBeyondGachaType(request.getBeyondGachaType()))
                        .addAllBeyondGachaItemList(prizes)
                        .setRetcode(result.getNumber());
        if (request.getScheduleId() == BeyondGachaCatalog.STANDARD_SCHEDULE)
            response.setWishInfo(
                    BeyondGachaCatalog.wishInfo(
                            player.getBeyondInventory().getWishedCatalogue()));
        packet.setData(response);
        session.send(packet);
    }
}
