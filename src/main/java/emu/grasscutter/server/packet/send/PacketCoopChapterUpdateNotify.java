package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.CoopChapterOuterClass.CoopChapter;
import emu.grasscutter.net.proto.CoopChapterUpdateNotifyOuterClass.CoopChapterUpdateNotify;

public class PacketCoopChapterUpdateNotify extends BasePacket {

    public PacketCoopChapterUpdateNotify(CoopChapter chapter) {
        super(PacketOpcodes.CoopChapterUpdateNotify);

        this.setData(CoopChapterUpdateNotify.newBuilder().addChapterList(chapter));
    }
}
