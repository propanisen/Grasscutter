package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondHallListing;
import emu.grasscutter.game.beyond.BeyondHallSystem;
import emu.grasscutter.game.beyond.BeyondPlayerProfiles;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallList.*;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameSession;

/** One hall, for the window of an invitation. */
@Opcodes(PacketOpcodes._BeyondHallInfoReq)
public final class HandlerBeyondHallInfoReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _BeyondHallInfoReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._BeyondHallInfoRsp, sequence);
        var response =
                _BeyondHallInfoRsp.newBuilder().setRetcode(Retcode.RET_HALL_OFFLINE.getNumber());
        for (var owner : BeyondHallSystem.openHalls(session.getPlayer())) {
            var hall = BeyondHallListing.entry(owner);
            if (hall.getHallGuid() == request.getHallGuid())
                response.setHall(hall).setOwner(BeyondPlayerProfiles.social(owner)).setRetcode(0);
        }
        packet.setData(response);
        session.send(packet);
    }
}
