package emu.grasscutter.server.packet.recv;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.beyond.BeyondAvatarSystem;
import emu.grasscutter.game.beyond.BeyondOutfitPlans;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondCreateAvatarReqOuterClass.BeyondCreateAvatarReq;
import emu.grasscutter.net.proto.BeyondCreateAvatarRspOuterClass.BeyondCreateAvatarRsp;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** The Miliastra creation screen's confirm: creates the Manekin body with its outfit. */
@Opcodes(PacketOpcodes.BeyondCreateAvatarReq)
public final class HandlerBeyondCreateAvatarReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = BeyondCreateAvatarReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var player = session.getPlayer();
        // Fields 1, 5 and 13 are not understood yet; log them to learn what the client sends.
        Grasscutter.getLogger()
                .info(
                        "Miliastra create request from {}: {}",
                        player.getUid(),
                        com.google.protobuf.TextFormat.shortDebugString(request));
        Retcode result;
        try {
            result =
                    BeyondAvatarSystem.createAvatar(
                            player,
                            request.getAvatarId(),
                            request.hasAvatarCostumeSet() ? request.getAvatarCostumeSet() : null);
        } catch (RuntimeException error) {
            Grasscutter.getLogger().error("Miliastra character creation failed", error);
            result = Retcode.RET_FAIL;
        }
        Grasscutter.getLogger()
                .info(
                        "Miliastra character {} for {}: {}",
                        request.getAvatarId(),
                        player.getUid(),
                        result);
        if (result == Retcode.RET_SUCC) {
            var created = player.getAvatars().getAvatarById(request.getAvatarId());
            BeyondOutfitPlans.setVoice(player, created, request.getVoiceId());
            // The client learns of its Miliastra characters only from this list; without it the
            // menu asks to create one again until the next login.
            session.send(
                    new emu.grasscutter.server.packet.send.PacketBeyondAvatarCostumeDataNotify(
                            player));
            session.send(
                    new emu.grasscutter.server.packet.send.PacketBeyondInventoryDataNotify(player));
            session.send(
                    new emu.grasscutter.server.packet.send.PacketBeyondCurAvatarNotify(
                            player.getBeyondAvatarGuid()));
        }
        var packet = new BasePacket(PacketOpcodes.BeyondCreateAvatarRsp, sequence);
        packet.setData(
                BeyondCreateAvatarRsp.newBuilder()
                        .setRetcode(result.getNumber())
                        .setAvatarId(request.getAvatarId())
                        .setAvatarName(request.getAvatarName()));
        session.send(packet);
    }
}
