package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.shop.CrystalShop;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.RechargeReqOuterClass.RechargeReq;
import emu.grasscutter.server.game.GameSession;

@Opcodes(PacketOpcodes.RechargeReq)
public class HandlerRechargeReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var request = RechargeReq.parseFrom(payload);
        CrystalShop.order(
                session.getPlayer(),
                request.hasCardProduct()
                        ? request.getCardProduct().getProductId()
                        : request.getMcoinProduct().getProductId());
    }
}
