package emu.grasscutter.server.packet.send;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.home.HomeLimitedShop;
import emu.grasscutter.game.home.HomeSceneItem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.*;
import emu.grasscutter.utils.ServerClock;
import java.time.ZonedDateTime;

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
     * The travelling salesman. The 7.3 client fills Tubby's realm overview from the basic info;
     * without this part it stays empty.
     */
    static HomeLimitedShopInfoOuterClass.HomeLimitedShopInfo limitedShopInfo(
            Player owner, HomeSceneItem homeScene) {
        var builder =
                HomeLimitedShopInfoOuterClass.HomeLimitedShopInfo.newBuilder().setUid(owner.getUid());
        // His own place in this realm. At Tubby's place the two stand inside each other.
        var defaults =
                homeScene == null
                        ? null
                        : GameData.getHomeworldDefaultSaveData().get(homeScene.getSceneId());
        var place = defaults == null ? null : defaults.getSalesmanPlace();
        if (place != null) {
            builder.setDjinnPos(place.getPos().toProto());
            if (place.getRot() != null) builder.setDjinnRot(place.getRot().toProto());
        } else if (homeScene != null && homeScene.getDjinnPos() != null) {
            builder.setDjinnPos(homeScene.getDjinnPos().toProto());
        }
        var times = HomeLimitedShop.times(ZonedDateTime.now(ServerClock.zone()));
        return builder.setNextOpenTime((int) times[0])
                .setNextGuestOpenTime((int) times[0])
                .setNextCloseTime((int) times[1])
                .build();
    }
}
