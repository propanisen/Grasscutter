package emu.grasscutter.server.packet.recv;

import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.NpcTalkReqOuterClass.NpcTalkReq;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketNpcTalkRsp;

@Opcodes(PacketOpcodes.NpcTalkReq)
public class HandlerNpcTalkReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        var req = NpcTalkReq.parseFrom(payload);

        int npcEntityId = req.getNpcEntityId() != 0 ? req.getNpcEntityId() : req.getEntityId();
        session.getPlayer().getTalkManager().triggerTalkAction(req.getTalkId(), npcEntityId);
        var scene = session.getPlayer().getScene();
        if (scene != null && scene.getEntityById(npcEntityId) instanceof EntityGadget gadget)
            gadget.onTalkDone(req.getTalkId());
        session.send(
                new PacketNpcTalkRsp(req.getNpcEntityId(), req.getTalkId(), req.getEntityId()));
        emu.grasscutter.game.gcg.GcgSystem.onTalk(session.getPlayer(), req.getTalkId());
    }
}
