package emu.grasscutter.game.home;

import static org.junit.jupiter.api.Assertions.assertEquals;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.ItemData;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.utils.JsonUtils;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A companion saved by the client is a character and a furniture item at the same time. */
final class HomeCompanionFurnitureTest {
    // Ids outside the real data, so that a loaded item table is not disturbed.
    private static final int COMPANION = 99368117;
    private static final int PAIMON = 99368134;
    private static final int SHELF = 99372401;

    private static void addItem(int id, String type) {
        var json = "{\"id\": " + id + ", \"specialFurnitureType\": \"" + type + "\"}";
        GameData.getItemDataMap().put(id, JsonUtils.decode(json, ItemData.class));
    }

    private static HomeFurnitureItem furniture(int id) {
        return HomeFurnitureItem.of()
                .furnitureId(id)
                .spawnPos(new Position())
                .spawnRot(new Position())
                .build();
    }

    @Test
    void companionIsSentAsFurnitureAndCharacter() {
        addItem(COMPANION, "NPC");
        addItem(PAIMON, "Paimon");
        addItem(SHELF, "");
        try {
            var npc =
                    HomeNPCItem.of()
                            .avatarId(10000029)
                            .spawnPos(new Position())
                            .spawnRot(new Position())
                            .build();
            var block =
                    HomeBlockItem.of()
                            .blockId(1)
                            .furnitureListRevision(1)
                            .deployFurnitureList(
                                    List.of(furniture(SHELF), furniture(COMPANION), furniture(PAIMON)))
                            .deployNPCList(List.of(npc))
                            .build();
            var proto = block.toProto();
            assertEquals(
                    List.of(SHELF, COMPANION, PAIMON),
                    proto.getDeployFurniureListList().stream()
                            .map(f -> f.getFurnitureId())
                            .toList());
            assertEquals(10000029, proto.getDeployNpcList(0).getAvatarId());

            // The map marker names the same object as the saved furniture item.
            npc.setFurnitureId(COMPANION);
            block.getDeployFurnitureList().get(1).setGuid(200101307);
            block.getMarkPointProtoFactories();
            assertEquals(200101307, npc.toMarkPointProto().getGuid());
        } finally {
            for (int id : new int[] {COMPANION, PAIMON, SHELF}) GameData.getItemDataMap().remove(id);
        }
    }
}
