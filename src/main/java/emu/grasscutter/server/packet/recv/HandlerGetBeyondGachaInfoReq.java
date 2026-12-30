package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.beyond.BeyondGachaCatalog;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetBeyondGachaInfoReqOuterClass.GetBeyondGachaInfoReq;
import emu.grasscutter.net.proto.PacketHeadOuterClass.PacketHead;
import emu.grasscutter.server.game.GameSession;

/** The list of the Miliastra wishes. */
@Opcodes(PacketOpcodes.GetBeyondGachaInfoReq)
public final class HandlerGetBeyondGachaInfoReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        GetBeyondGachaInfoReq.parseFrom(payload);
        int sequence = header == null ? 0 : PacketHead.parseFrom(header).getClientSequenceId();
        var packet = new BasePacket(PacketOpcodes._GetBeyondGachaInfoRsp, sequence);
        packet.setData(
                BeyondGachaCatalog.info(
                        session.getPlayer().getBeyondInventory().getWishedCatalogue(),
                        session.getPlayer().getBeyondAvatarId() == 10000117));
        session.send(packet);
    }
}
