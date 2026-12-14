package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.avatar.AvatarExtraLevelHelper;
import emu.grasscutter.game.avatar.AvatarGuidCodec;
import emu.grasscutter.net.packet.Opcodes;
import emu.grasscutter.net.packet.PacketHandler;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.AvatarExtraLevelUpgradeReq._AvatarExtraLevelUpgradeReq;
import emu.grasscutter.net.proto.ParsedExtraLevelUpgradeReq;
import emu.grasscutter.server.game.GameSession;

/** Raises a character above level 90 (to 95, then 100). */
@Opcodes(PacketOpcodes._AvatarExtraLevelUpgradeReq)
public class HandlerAvatarExtraLevelUpgradeReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var player = session.getPlayer();
        var req = _AvatarExtraLevelUpgradeReq.parseFrom(payload);
        long guid = AvatarGuidCodec.resolve(player, req.getAvatarGuid());
        AvatarExtraLevelHelper.handleExtraLevelRequest(
                player,
                PacketOpcodes._AvatarExtraLevelUpgradeReq,
                new ParsedExtraLevelUpgradeReq(guid, 0, "_AvatarExtraLevelUpgradeReq"),
                payload.length);
    }
}
