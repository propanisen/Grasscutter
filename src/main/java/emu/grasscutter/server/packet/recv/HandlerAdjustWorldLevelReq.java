package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.Opcodes;
import emu.grasscutter.net.packet.PacketHandler;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.AdjustWorldLevelReqOuterClass.AdjustWorldLevelReq;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketAdjustWorldLevelRsp;

/** The World Level button in the menu: lower it by one, or bring it back up. */
@Opcodes(PacketOpcodes.AdjustWorldLevelReq)
public class HandlerAdjustWorldLevelReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var player = session.getPlayer();
        var req = AdjustWorldLevelReq.parseFrom(payload);
        boolean changed = player.adjustWorldLevel(req.getExpectWorldLevel());
        session.send(new PacketAdjustWorldLevelRsp(player.getWorldLevel(), changed));
    }
}
