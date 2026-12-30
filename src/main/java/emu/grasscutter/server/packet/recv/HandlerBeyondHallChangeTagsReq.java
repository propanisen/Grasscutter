package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallChange.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes._BeyondHallChangeTagsReq)
public final class HandlerBeyondHallChangeTagsReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondHallChangeTagsReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondHallChangeTagsRsp, sequence);
        var result =
                BeyondHallSystem.changeTags(session.getPlayer(), request.getTagListList());
        packet.setData(
                _BeyondHallChangeTagsRsp.newBuilder()
                        .addAllTagList(request.getTagListList())
                        .setRetcode(result.getNumber()));
        session.send(packet);
    }
}
