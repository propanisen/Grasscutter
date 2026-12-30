package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.beyond.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel._BeyondArchiveNotify;

/** The new state of a level the player has uploaded in the editor. */
public final class PacketBeyondArchiveNotify extends BasePacket {
    public PacketBeyondArchiveNotify(WonderlandLevel level) {
        super(PacketOpcodes._BeyondArchiveNotify);
        setData(_BeyondArchiveNotify.newBuilder().setArchive(BeyondEditorLevels.archive(level)));
    }
}
