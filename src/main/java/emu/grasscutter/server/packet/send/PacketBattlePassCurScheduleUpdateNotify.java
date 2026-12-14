package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.battlepass.SafeBattlePassSchedule;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BattlePassCurScheduleUpdateNotifyOuterClass.BattlePassCurScheduleUpdateNotify;

public class PacketBattlePassCurScheduleUpdateNotify extends BasePacket {

    public PacketBattlePassCurScheduleUpdateNotify(Player player) {
        super(PacketOpcodes.BattlePassCurScheduleUpdateNotify);

        // Built first: it may start a new season, which makes the pass unviewed again.
        var schedule = player.getBattlePassManager().getScheduleProto();
        var proto = BattlePassCurScheduleUpdateNotify.newBuilder();

        // The client plays the season video on every open while this outer flag is false.
        proto.setHaveCurSchedule(true)
                .setIsViewed(player.getBattlePassManager().isViewed())
                .setCurSchedule(schedule)
                .setBattlePassPlan(SafeBattlePassSchedule.notifyPlan(player))
                .setHBHFBAGFADF(player.getBattlePassManager().isPlanNoRemind());

        setData(proto.build());
    }
}
