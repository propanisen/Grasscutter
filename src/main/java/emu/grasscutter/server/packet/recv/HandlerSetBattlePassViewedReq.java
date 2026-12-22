package emu.grasscutter.server.packet.recv;

import com.google.protobuf.UnknownFieldSet;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.SetBattlePassViewedReqOuterClass.SetBattlePassViewedReq;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketBattlePassCurScheduleUpdateNotify;
import emu.grasscutter.server.packet.send.PacketSetBattlePassViewedRsp;
import emu.grasscutter.utils.logging.SilentErrors;

@Opcodes(PacketOpcodes.SetBattlePassViewedReq)
public class HandlerSetBattlePassViewedReq extends PacketHandler {
    @Override
    public void handle(GameSession session, byte[] header, byte[] payload) throws Exception {
        int scheduleId = 6700;
        try {
            var req = SetBattlePassViewedReq.parseFrom(payload);
            if (req.getScheduleId() > 0) scheduleId = req.getScheduleId();
        } catch (Throwable ignored) {
            SilentErrors.note(ignored);
        }
        if (payload != null && payload.length > 0 && scheduleId == 6700) {
            try {
                UnknownFieldSet fields = UnknownFieldSet.parseFrom(payload);
                for (int fieldNumber : new int[] {2, 1, 7, 12, 5}) {
                    UnknownFieldSet.Field field = fields.getField(fieldNumber);
                    if (field != null && !field.getVarintList().isEmpty()) {
                        long value = field.getVarintList().get(0);
                        if (value > 0 && value <= Integer.MAX_VALUE) {
                            scheduleId = (int) value;
                            break;
                        }
                    }
                }
            } catch (Throwable throwable) {
                Grasscutter.getLogger().warn("SetBattlePassViewed parse: {}", throwable.toString());
            }
        }
        if (session.getPlayer() != null && session.getPlayer().getBattlePassManager() != null) {
            session.getPlayer().getBattlePassManager().updateViewed();
            session.getPlayer().getBattlePassManager().save();
        }
        session.send(new PacketSetBattlePassViewedRsp(scheduleId));
        // The client keeps the flag of the last notify, so without this it stays unviewed.
        if (session.getPlayer() != null && session.getPlayer().getBattlePassManager() != null) {
            session.send(new PacketBattlePassCurScheduleUpdateNotify(session.getPlayer()));
        }
    }
}
