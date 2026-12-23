package emu.grasscutter.server.packet.send;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.CoopDataNotifyOuterClass.CoopDataNotify;

public class PacketCoopDataNotify extends BasePacket {

    public PacketCoopDataNotify(Player player) {
        super(PacketOpcodes.CoopDataNotify);

        var hangouts = player.getHangoutManager();
        int currentPoint = hangouts.getCurrentPoint();
        var proto =
                CoopDataNotify.newBuilder()
                        .setIsHaveProgress(currentPoint != 0)
                        .setCurCoopPoint(currentPoint)
                        .addAllViewedChapterList(hangouts.getViewedChapters());
        GameData.getCoopChapterDataMap()
                .values()
                .forEach(chapter -> proto.addChapterList(hangouts.chapterProto(chapter)));

        this.setData(proto);
    }
}
