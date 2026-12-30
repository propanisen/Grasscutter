package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.beyond.BeyondHallListing;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondHallList._BeyondHallInviteNotify;

public final class PacketBeyondHallInviteNotify extends BasePacket {
    public PacketBeyondHallInviteNotify(Player owner) {
        super(PacketOpcodes._BeyondHallInviteNotify);
        setData(
                _BeyondHallInviteNotify.newBuilder()
                        .setSource(owner.getOnlinePlayerInfo())
                        .setHallGuid(PacketBeyondHallDataNotify.hallGuid(owner))
                        .setHall(BeyondHallListing.entry(owner)));
    }
}
