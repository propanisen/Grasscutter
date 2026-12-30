package emu.grasscutter.game.beyond;

import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.proto.BeyondHallList.*;
import emu.grasscutter.server.packet.send.PacketBeyondHallDataNotify;

/** How the hall list shows the hall of a player. */
public final class BeyondHallListing {
    private BeyondHallListing() {}

    public static _BeyondHallListEntry entry(Player owner) {
        var hall = owner.getPrivateHall();
        var state =
                _BeyondHallListState.newBuilder()
                        .setMaxPlayerCount(PacketBeyondHallDataNotify.PRIVATE_PLACES)
                        .setHallId(hall.getTemplate())
                        .setAuth(_BeyondHallAuth.newBuilder().setAuthMode(hall.getAuthMode()))
                        .setText(
                                _BeyondHallText.newBuilder()
                                        .addAllTagList(hall.getTags())
                                        .setDescription(hall.getDescription()));
        for (var member : owner.getScene().getPlayers()) state.addPlayerUidList(member.getUid());
        state.setPlayerCount(state.getPlayerUidListCount());
        return _BeyondHallListEntry.newBuilder()
                .setHallGuid(PacketBeyondHallDataNotify.hallGuid(owner))
                .setOwnerUid(owner.getUid())
                .setCreateTime(hall.getCreateTime())
                .setEndTime(PacketBeyondHallDataNotify.endTime())
                .setName(_BeyondHallListName.newBuilder().setName(owner.getNickname()))
                .setHolder(_BeyondHallListStateHolder.newBuilder().setState(state))
                .build();
    }
}
