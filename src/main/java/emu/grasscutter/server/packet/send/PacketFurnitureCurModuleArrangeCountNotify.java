package emu.grasscutter.server.packet.send;

import emu.grasscutter.game.home.HomeFurnitureItem;
import emu.grasscutter.game.home.HomeSceneItem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.FurnitureCurModuleArrangeCountNotifyOuterClass;
import emu.grasscutter.net.proto.Uint32PairOuterClass.Uint32Pair;
import java.util.Map;
import java.util.TreeMap;

public class PacketFurnitureCurModuleArrangeCountNotify extends BasePacket {

    public PacketFurnitureCurModuleArrangeCountNotify(Player player) {
        super(PacketOpcodes.FurnitureCurModuleArrangeCountNotify);

        var proto =
                FurnitureCurModuleArrangeCountNotifyOuterClass.FurnitureCurModuleArrangeCountNotify
                        .newBuilder();

        countPlacedFurniture(player)
                .forEach(
                        (furnitureId, count) ->
                                proto.addFurnitureArrangeCountList(
                                        Uint32Pair.newBuilder()
                                                .setKey(furnitureId)
                                                .setValue(count)));

        this.setData(proto);
    }

    /** Placed furniture of the current realm (outdoor scene and main house room) by item id. */
    static Map<Integer, Integer> countPlacedFurniture(Player player) {
        var counts = new TreeMap<Integer, Integer>();
        if (player == null || player.getHome() == null || player.getCurrentRealmId() <= 0) {
            return counts;
        }

        var home = player.getHome();
        var outdoorSceneId = player.getCurrentRealmId() + 2000;
        try {
            addScene(counts, home.getHomeSceneItem(outdoorSceneId));
            addScene(counts, home.getMainHouseItem(outdoorSceneId));
        } catch (RuntimeException ignored) {
            // Missing realm data: send what was counted so far.
        }
        return counts;
    }

    private static void addScene(Map<Integer, Integer> counts, HomeSceneItem scene) {
        if (scene == null || scene.getBlockItems() == null) {
            return;
        }
        for (var block : scene.getBlockItems().values()) {
            if (block.getDeployFurnitureList() == null) {
                continue;
            }
            for (HomeFurnitureItem furniture : block.getDeployFurnitureList()) {
                if (furniture != null && furniture.getFurnitureId() > 0) {
                    counts.merge(furniture.getFurnitureId(), 1, Integer::sum);
                }
            }
        }
    }
}
