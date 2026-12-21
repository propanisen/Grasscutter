package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.RetcodeOuterClass;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketChangeWorldToSingleModeRsp;

/** A player leaves co-op for their own world (7.3 CmdId 26157, empty request). */
@Opcodes(PacketOpcodes.ChangeWorldToSingleModeReq)
public class HandlerChangeWorldToSingleModeReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var player = session.getPlayer();
        var world = player == null ? null : player.getWorld();
        boolean left =
                world != null
                        && world.isMultiplayer()
                        && session.getServer().getMultiplayerSystem().leaveCoop(player);
        session.send(
                new PacketChangeWorldToSingleModeRsp(
                        left ? 0 : RetcodeOuterClass.Retcode.RET_FAIL_VALUE));
    }
}
