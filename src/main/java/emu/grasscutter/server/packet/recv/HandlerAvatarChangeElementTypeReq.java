package emu.grasscutter.server.packet.recv;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.beyond.BeyondAvatarSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.AvatarChangeElementTypeReqOuterClass.AvatarChangeElementTypeReq;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketAvatarChangeElementTypeRsp;

/** Changes the currently active avatars Element if possible */
@Opcodes(PacketOpcodes.AvatarChangeElementTypeReq)
public class HandlerAvatarChangeElementTypeReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = AvatarChangeElementTypeReq.parseFrom(payload);
        var area = GameData.getWorldAreaDataMap().get(req.getAreaId());

        if (area == null
                || area.getElementType() == null
                || area.getElementType().getDepotIndex() <= 0) {
            session.send(new PacketAvatarChangeElementTypeRsp(Retcode.RET_SVR_ERROR_VALUE));
            return;
        }

        var player = session.getPlayer();
        var avatar = player.getTeamManager().getCurrentAvatarEntity().getAvatar();
        // The Wonderland figures take their element from the Traveler.
        if (BeyondAvatarSystem.isFigure(avatar.getAvatarId()))
            avatar = player.getAvatars().getAvatarById(player.getMainCharacterId());
        if (avatar == null || !avatar.changeElement(area.getElementType())) {
            session.send(new PacketAvatarChangeElementTypeRsp(Retcode.RET_SVR_ERROR_VALUE));
            return;
        }

        // Success
        session.send(new PacketAvatarChangeElementTypeRsp());
    }
}
