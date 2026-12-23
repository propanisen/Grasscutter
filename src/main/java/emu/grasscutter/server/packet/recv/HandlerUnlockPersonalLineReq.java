package emu.grasscutter.server.packet.recv;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.game.quest.StoryQuestLines;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.net.proto.UnlockPersonalLineReqOuterClass.UnlockPersonalLineReq;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketUnlockPersonalLineRsp;

/**
 * Opens a Story Quest with a Story Key. 7.1 has two requests of this shape and nothing tells them
 * apart, so both land here.
 */
@Opcodes(PacketOpcodes.UnlockPersonalLineReq)
public class HandlerUnlockPersonalLineReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        handleRequest(session, PacketOpcodes.UnlockPersonalLineReq, payload);
    }

    static void handleRequest(GameSession session, int opcode, byte[] payload) throws Exception {
        var req = UnlockPersonalLineReq.parseFrom(payload);
        var player = session.getPlayer();
        int id = req.getPersonalLineId();
        var line = GameData.getPersonalLineDataMap().get(id);
        if (line == null) {
            session.send(new PacketUnlockPersonalLineRsp(id, Retcode.RET_FAIL));
            return;
        }

        var state = StoryQuestLines.stateOf(player, line);
        boolean paid = player.getPersonalLineList().contains(id);
        Grasscutter.getLogger()
                .debug(
                        "Story Quest request: opcode={} uid={} id={} state={} paid={} keys={}",
                        opcode,
                        player.getUid(),
                        id,
                        state,
                        paid,
                        player.getLegendaryKey());

        switch (state) {
            case CAN_UNLOCK -> {
                if (!paid && player.getLegendaryKey() < 1) {
                    session.send(new PacketUnlockPersonalLineRsp(id, Retcode.RET_FAIL));
                    return;
                }
                if (!paid) player.useLegendaryKey(1);
                StoryQuestLines.unlock(player, line);
            }
            case LOCKED_LEVEL, LOCKED_QUEST -> {
                session.send(new PacketUnlockPersonalLineRsp(id, Retcode.RET_FAIL));
                return;
            }
            default -> {}
        }
        session.send(new PacketUnlockPersonalLineRsp(id, 1, line.getChapterId()));
    }
}
