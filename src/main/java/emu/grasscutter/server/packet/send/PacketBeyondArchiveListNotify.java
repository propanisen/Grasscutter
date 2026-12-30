package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.beyond.BeyondEditorLevels;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel._BeyondArchiveListNotify;

/** The levels the player has uploaded in the editor. */
public final class PacketBeyondArchiveListNotify extends BasePacket {
    public PacketBeyondArchiveListNotify(Player player) {
        super(PacketOpcodes._BeyondArchiveListNotify);
        var data = _BeyondArchiveListNotify.newBuilder();
        for (var level : BeyondEditorLevels.of(player))
            data.addArchiveList(BeyondEditorLevels.archive(level));
        setData(data);
    }
}
