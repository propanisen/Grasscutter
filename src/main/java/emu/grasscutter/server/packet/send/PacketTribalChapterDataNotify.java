package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.TribalChronicles;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.TribalChapterDataNotifyOuterClass.TribalChapterDataNotify;

public class PacketTribalChapterDataNotify extends BasePacket {

    public PacketTribalChapterDataNotify(Player player) {
        super(PacketOpcodes.TribalChapterDataNotify);

        this.setData(
                TribalChapterDataNotify.newBuilder()
                        .addAllChapterList(TribalChronicles.infos(player)));
    }
}
