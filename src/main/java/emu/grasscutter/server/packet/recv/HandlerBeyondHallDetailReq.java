package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondHallListing;
import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.game.beyond.BeyondPlayerProfiles;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallList.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** The game asks for the halls of the open list again every few seconds. */
@Opcodes(PacketOpcodes._BeyondHallDetailReq)
public final class HandlerBeyondHallDetailReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondHallDetailReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondHallDetailRsp, sequence);
        var response =
                _BeyondHallDetailRsp.newBuilder().addAllHallGuidList(request.getHallGuidListList());
        for (var owner : BeyondHallSystem.openHalls(session.getPlayer())) {
            var hall = BeyondHallListing.entry(owner);
            if (request.getHallGuidListList().contains(hall.getHallGuid()))
                response.addHallList(hall).addOwnerList(BeyondPlayerProfiles.social(owner));
        }
        packet.setData(response);
        session.send(packet);
    }
}
