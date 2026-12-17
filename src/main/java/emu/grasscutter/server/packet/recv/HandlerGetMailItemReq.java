package emu.grasscutter.server.packet.recv;

import emu.grasscutter.net.packet.Opcodes;
import emu.grasscutter.net.packet.PacketHandler;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.game.mail.MailIdWire;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketGetMailItemRsp;

@Opcodes(PacketOpcodes.GetMailItemReq)
public class HandlerGetMailItemReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {

        var player = session.getPlayer();
        var mailIds = MailIdWire.parse(payload);
        MailIdWire.log("GetMailItemReq", PacketOpcodes.GetMailItemReq, player.getUid(), mailIds);

        var mailHandler = player.getMailHandler();

        synchronized (player) {
            var indexes =
                    mailIds.stream()
                            .distinct()
                            .map(mailHandler::toInternalMailIndex)
                            .filter(index -> index >= 0)
                            .toList();
            session.send(new PacketGetMailItemRsp(player, indexes));
        }
    }
}
