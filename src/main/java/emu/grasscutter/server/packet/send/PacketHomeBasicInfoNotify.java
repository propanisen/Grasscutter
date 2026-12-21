package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.home.HomeSceneItem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.*;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;

public class PacketHomeBasicInfoNotify extends BasePacket {

    public PacketHomeBasicInfoNotify(Player player, boolean editMode) {
        super(PacketOpcodes.HomeBasicInfoNotify);

        if (player.getCurrentRealmId() <= 0 && player.getCurHomeWorld() == null) {
            return;
        }

        var proto = HomeBasicInfoNotifyOuterClass.HomeBasicInfoNotify.newBuilder();
        var home = player.getCurHomeWorld().getHome();
        var owner = home.getPlayer();
        var sceneId = owner.getCurrentRealmId() + 2000;
        var homeScene = home.getHomeSceneItem(sceneId);

        proto.setBasicInfo(
                HomeBasicInfoOuterClass.HomeBasicInfo.newBuilder()
                        .setCurModuleId(owner.getCurrentRealmId())
                        .setCurRoomSceneId(homeScene.getRoomSceneId())
                        .setIsInEditMode(editMode)
                        .setHomeOwnerUid(owner.getUid())
                        .setExp(home.getExp())
                        .setLevel(home.getLevel())
                        .setOwnerNickName(owner.getNickname())
                        .setLimitedShopInfo(limitedShopInfo(owner, homeScene))
                        .build());

        this.setData(proto);
    }

    /**
     * Tubby's limited shop: open from Saturday 04:00 to Monday 04:00 (server time). The 7.3 client
     * fills Tubby's realm overview from the basic info; without this part it stays empty.
     */
    static HomeLimitedShopInfoOuterClass.HomeLimitedShopInfo limitedShopInfo(
            Player owner, HomeSceneItem homeScene) {
        var builder =
                HomeLimitedShopInfoOuterClass.HomeLimitedShopInfo.newBuilder().setUid(owner.getUid());
        if (homeScene != null && homeScene.getDjinnPos() != null) {
            builder.setDjinnPos(homeScene.getDjinnPos().toProto());
        }
        var times = shopTimes(ZonedDateTime.now(ZoneId.systemDefault()));
        return builder.setNextOpenTime((int) times[0])
                .setNextGuestOpenTime((int) times[0])
                .setNextCloseTime((int) times[1])
                .build();
    }

    /** {open, close} in epoch seconds: the current opening if the shop is open now, else the next. */
    static long[] shopTimes(ZonedDateTime now) {
        var open =
                now.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY))
                        .with(LocalTime.of(4, 0));
        if (open.isAfter(now)) {
            open = open.minusWeeks(1);
        }
        var close = open.plusDays(2);
        if (!close.isAfter(now)) {
            open = open.plusWeeks(1);
            close = open.plusDays(2);
        }
        return new long[] {open.toEpochSecond(), close.toEpochSecond()};
    }
}
