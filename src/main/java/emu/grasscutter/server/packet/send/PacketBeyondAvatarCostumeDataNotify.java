package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.beyond.BeyondAvatarSystem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondAvatarCostumeDataNotifyOuterClass.BeyondAvatarCostumeDataNotify;
import emu.grasscutter.net.proto.BeyondAvatarCostumeDataOuterClass.BeyondAvatarCostumeData;
import emu.grasscutter.net.proto.BeyondCostumeDisplayInfoOuterClass.BeyondCostumeDisplayInfo;
import emu.grasscutter.net.proto.BeyondCostumePlanNameOuterClass.BeyondCostumePlanName;

/** The owned mannequins' actual saved outfits, with one local starter plan. */
public final class PacketBeyondAvatarCostumeDataNotify extends BasePacket {
    public PacketBeyondAvatarCostumeDataNotify(Player player) {
        super(PacketOpcodes.BeyondAvatarCostumeDataNotify);
        var data = BeyondAvatarCostumeDataNotify.newBuilder();
        for (var avatar : player.getAvatars()) {
            var outfit = BeyondAvatarSystem.outfit(avatar);
            if (outfit == null) continue;
            var entry =
                    BeyondAvatarCostumeData.newBuilder()
                            .setAvatarGuid(avatar.getGuid())
                            .addCostumeSetList(outfit)
                            .addPlanNameList(
                                    BeyondCostumePlanName.newBuilder()
                                            .setDataIndex(0)
                                            .setName("默认装扮"))
                            .setDisplayInfo(
                                    BeyondCostumeDisplayInfo.newBuilder()
                                            .setAvatarGuid(avatar.getGuid())
                                            .addDisplayStyleIndexList(0));
            emu.grasscutter.game.shop.ShopProbe.set(entry, emu.grasscutter.game.shop.ShopProbe.COSTUME_SET);
            data.addAvatarDataList(entry);
        }
        setData(data);
    }
}
