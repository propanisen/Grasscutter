package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.beyond.BeyondEditorLevels;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondLevel._BeyondUploadSlotsNotify;

/** How many levels of the editor a player may keep on the server. */
public final class PacketBeyondUploadSlotsNotify extends BasePacket {
    public PacketBeyondUploadSlotsNotify() {
        super(PacketOpcodes._BeyondUploadSlotsNotify);
        setData(_BeyondUploadSlotsNotify.newBuilder().setSlots(BeyondEditorLevels.MAX_LEVELS));
    }
}
