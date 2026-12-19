package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/**
 * The client asks for its mute list at every login. There is no mute list on this server; the
 * answer is an empty GetPlayerMutelistRsp (7.3: retcode 6, list 15), so all fields stay unset.
 */
@Opcodes(PacketOpcodes._GetPlayerMutelistReq)
public class HandlerGetPlayerMutelistReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._GetPlayerMutelistRsp, sequence);
        packet.setData(new byte[0]);
        session.send(packet);
    }
}
