package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetShopBatchReq._GetShopBatchReq;
import emu.grasscutter.net.proto.GetShopBatchRsp._GetShopBatchRsp;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketGetShopRsp;

/**
 * Sent at login with the Miliastra merchant's six shops (100000-105000). The merchant builds its
 * tabs from this answer; an empty one leaves it without tabs.
 */
@Opcodes(PacketOpcodes.GetShopBatchReq)
public class HandlerGetShopBatchReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = _GetShopBatchReq.parseFrom(payload);
        var player = session.getPlayer();
        var response = _GetShopBatchRsp.newBuilder();
        synchronized (player.getInventory()) {
            for (int shopType : request.getShopTypeListList())
                response.addShopList(PacketGetShopRsp.buildShop(player, shopType));
            player.save();
        }
        var packet = new BasePacket(PacketOpcodes.GetShopBatchRsp);
        packet.setData(response);
        session.send(packet);
    }
}
