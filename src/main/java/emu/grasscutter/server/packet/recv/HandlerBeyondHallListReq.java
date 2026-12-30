package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondHallListing;
import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.game.beyond.BeyondPlayerProfiles;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallList.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** The open halls of the other players. */
@Opcodes(PacketOpcodes._BeyondHallListReq)
public final class HandlerBeyondHallListReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        _BeyondHallListReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondHallListRsp, sequence);
        var response = _BeyondHallListRsp.newBuilder();
        for (var owner : BeyondHallSystem.openHalls(session.getPlayer()))
            response.addHallList(BeyondHallListing.entry(owner))
                    .addOwnerList(BeyondPlayerProfiles.social(owner));
        packet.setData(response);
        session.send(packet);
    }
}
