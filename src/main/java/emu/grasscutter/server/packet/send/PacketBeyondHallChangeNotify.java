package emu.grasscutter.server.packet.send;

import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.BeyondHallAuthMode._BeyondHallAuthMode;
import emu.grasscutter.net.proto.BeyondHallChange.*;
import emu.grasscutter.net.proto.BeyondHallChangeAuthModeNotify._BeyondHallChangeAuthModeNotify;
import java.util.List;

/** One changed setting of a private hall, for everybody in it. */
public final class PacketBeyondHallChangeNotify extends BasePacket {
    public PacketBeyondHallChangeNotify(long hallGuid, _BeyondHallAuthMode.Value mode) {
        super(PacketOpcodes._BeyondHallChangeAuthModeNotify);
        setData(
                _BeyondHallChangeAuthModeNotify.newBuilder()
                        .setHallGuid(hallGuid)
                        .setAuthMode(mode));
    }

    public PacketBeyondHallChangeNotify(long hallGuid, List<Integer> tags) {
        super(PacketOpcodes._BeyondHallChangeTagsNotify);
        setData(
                _BeyondHallChangeTagsNotify.newBuilder().setHallGuid(hallGuid).addAllTagList(tags));
    }

    public PacketBeyondHallChangeNotify(long hallGuid, int music) {
        super(PacketOpcodes._BeyondHallChangeBgmNotify);
        setData(_BeyondHallChangeBgmNotify.newBuilder().setHallGuid(hallGuid).setBgmId(music));
    }

    public PacketBeyondHallChangeNotify(long hallGuid, String description) {
        super(PacketOpcodes._BeyondHallChangeDescriptionNotify);
        setData(
                _BeyondHallChangeDescriptionNotify.newBuilder()
                        .setHallGuid(hallGuid)
                        .setDescription(description));
    }
}
