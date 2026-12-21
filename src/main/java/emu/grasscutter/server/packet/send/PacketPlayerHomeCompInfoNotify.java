package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.*;
import java.util.List;
import java.util.TreeSet;

public class PacketPlayerHomeCompInfoNotify extends BasePacket {

    public PacketPlayerHomeCompInfoNotify(Player player) {
        super(PacketOpcodes.PlayerHomeCompInfoNotify);

        if (player.getRealmList() == null) {
            // Do not send
            return;
        }

        PlayerHomeCompInfoNotifyOuterClass.PlayerHomeCompInfoNotify proto =
                PlayerHomeCompInfoNotifyOuterClass.PlayerHomeCompInfoNotify.newBuilder()
                        .setCompInfo(
                                PlayerHomeCompInfoOuterClass.PlayerHomeCompInfo.newBuilder()
                                        .addAllUnlockedModuleIdList(player.getRealmList())
                                        .addAllLevelupRewardGotLevelList(rewardedLevels(player))
                                        .addAllSeenModuleIdList(seenRealms(player))
                                        .setFriendEnterHomeOptionValue(
                                                player.getHome().getEnterHomeOption())
                                        .build())
                        .build();

        this.setData(proto);
    }

    /** Trust rank 1 has no reward and counts as claimed, as in the first teapot implementation. */
    static List<Integer> rewardedLevels(Player player) {
        var levels = new TreeSet<Integer>();
        if (player.getHomeRewardedLevels() != null) levels.addAll(player.getHomeRewardedLevels());
        levels.add(1);
        return List.copyOf(levels);
    }

    /** The realm the player lives in has been seen, even if the client never reported it. */
    static List<Integer> seenRealms(Player player) {
        var seen = new TreeSet<Integer>();
        if (player.getSeenRealmList() != null) seen.addAll(player.getSeenRealmList());
        if (player.getCurrentRealmId() > 0) seen.add(player.getCurrentRealmId());
        return List.copyOf(seen);
    }
}
