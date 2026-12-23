package emu.grasscutter.server.packet.recv;

import com.google.protobuf.UnknownFieldSet;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.server.game.GameSession;

/** Its only field is the chapter id; the number of that field in 7.3 is not known. */
@Opcodes(PacketOpcodes.SetCoopChapterViewedReq)
public class HandlerSetCoopChapterViewedReq extends PacketHandler {

    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int chapterId =
                UnknownFieldSet.parseFrom(payload).asMap().values().stream()
                        .flatMap(field -> field.getVarintList().stream())
                        .mapToInt(Long::intValue)
                        .findFirst()
                        .orElse(0);
        session.getPlayer().getHangoutManager().setViewed(chapterId);
    }
}
