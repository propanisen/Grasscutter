package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.beyond.BeyondAvatarSystem;
import emu.grasscutter.game.beyond.BeyondFigureState;
import emu.grasscutter.game.beyond.BeyondOutfitPlans;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.BeyondAvatarCostumeDataNotifyOuterClass.BeyondAvatarCostumeDataNotify;
import emu.grasscutter.net.proto.BeyondAvatarCostumeDataOuterClass.BeyondAvatarCostumeData;
import emu.grasscutter.net.proto.BeyondCostumeDisplayInfoOuterClass.BeyondCostumeDisplayInfo;
import emu.grasscutter.net.proto.BeyondCostumePlanNameOuterClass.BeyondCostumePlanName;
import emu.grasscutter.net.proto.Uint32PairOuterClass.Uint32Pair;
import java.util.*;

/** The outfit plans, quick bar and voice of every Miliastra figure the player owns. */
public final class PacketBeyondAvatarCostumeDataNotify extends BasePacket {
    public PacketBeyondAvatarCostumeDataNotify(Player player) {
        super(PacketOpcodes.BeyondAvatarCostumeDataNotify);
        var data = BeyondAvatarCostumeDataNotify.newBuilder();
        for (var avatar : player.getAvatars()) {
            var outfit = BeyondAvatarSystem.outfit(avatar);
            if (outfit == null) continue;
            var state = BeyondOutfitPlans.state(player, avatar);
            var entry =
                    BeyondAvatarCostumeData.newBuilder()
                            .setAvatarGuid(avatar.getGuid())
                            .setVoiceId(state.getVoice())
                            .setCurCostumeSetIndex(state.getCurrentPlan())
                            .addAllCostumeSetList(BeyondOutfitPlans.plans(state))
                            .addAllExpressionList(BeyondOutfitPlans.quickBar(state))
                            .addAllStyleOrderList(order(state))
                            .setDisplayInfo(
                                    BeyondCostumeDisplayInfo.newBuilder()
                                            .setAvatarGuid(avatar.getGuid())
                                            .addDisplayStyleIndexList(state.getCurrentPlan()));
            state.getPlanNames()
                    .forEach((index, name) ->
                            entry.addPlanNameList(
                                    BeyondCostumePlanName.newBuilder()
                                            .setDataIndex(index)
                                            .setName(name)));
            data.addAvatarDataList(entry);
        }
        setData(data);
    }

    /** The plan list only shows plans that have a row here. */
    static List<Uint32Pair> order(BeyondFigureState state) {
        var rows = new ArrayList<Uint32Pair>();
        new TreeMap<>(state.getPlanOrder())
                .forEach((row, plan) ->
                        rows.add(Uint32Pair.newBuilder().setKey(row).setValue(plan).build()));
        return rows;
    }
}
