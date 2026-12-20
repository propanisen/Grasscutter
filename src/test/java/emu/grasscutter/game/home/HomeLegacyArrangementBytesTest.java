package emu.grasscutter.game.home;

import static org.junit.jupiter.api.Assertions.*;

import com.google.protobuf.CodedOutputStream;
import emu.grasscutter.GameConstants;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;

/**
 * Raw layout bytes saved by a 7.2 client use 7.2 field numbers. 7.2 put the deployed furniture on
 * field 1, which 7.3 reads as furniture_group_list; resending those bytes sent the whole old
 * layout (main house included) to the client as broken furniture groups.
 */
final class HomeLegacyArrangementBytesTest {
    @Test
    void bytesWithoutVersionAreNotResent() throws Exception {
        var block = block(legacyBlockBytes(), null);
        var proto = block.toProto();
        assertEquals(0, proto.getFurnitureGroupListCount());
        assertTrue(proto.getUnknownFields().asMap().isEmpty());
        assertEquals(1, proto.getBlockId());
    }

    @Test
    void bytesFromCurrentVersionAreKept() throws Exception {
        var block = block(legacyBlockBytes(), GameConstants.VERSION);
        assertEquals(1, block.toProto().getFurnitureGroupListCount());
    }

    @Test
    void sceneBytesWithoutVersionAreNotResent() throws Exception {
        var out = new ByteArrayOutputStream();
        var coded = CodedOutputStream.newInstance(out);
        coded.writeUInt32(29999, 7); // a field the 7.3 model does not know
        coded.flush();
        var scene =
                HomeSceneItem.of()
                        .sceneId(2001)
                        .blockItems(new java.util.HashMap<>())
                        .bornPos(new emu.grasscutter.game.world.Position())
                        .djinnPos(new emu.grasscutter.game.world.Position())
                        .arrangementData(out.toByteArray())
                        .build();
        assertTrue(scene.toProto().getUnknownFields().asMap().isEmpty());
        scene.setArrangementDataVersion(GameConstants.VERSION);
        assertFalse(scene.toProto().getUnknownFields().asMap().isEmpty());
    }

    @Test
    void layoutSavedWithSwappedListsIsMovedBackOnce() {
        var house = HomeFurnitureItem.of()
                        .furnitureId(3750102)
                        .guid(200101002)
                        .spawnPos(new emu.grasscutter.game.world.Position(803.56f, 318.15f, 120.93f))
                        .spawnRot(new emu.grasscutter.game.world.Position())
                        .build();
        var block = block(null, GameConstants.VERSION);
        block.setDeployFurnitureList(java.util.List.of());
        block.setPersistentFurnitureList(java.util.List.of(house));
        var proto = block.toProto();
        assertEquals(1, proto.getDeployFurniureListCount());
        assertEquals(3750102, proto.getDeployFurniureList(0).getFurnitureId());
        assertEquals(0, proto.getPersistentFurnitureListCount());
        assertEquals(1, block.getFurnitureListRevision());

        // Once migrated, a persistent-only list stays where it is.
        block.setDeployFurnitureList(java.util.List.of());
        block.setPersistentFurnitureList(java.util.List.of(house));
        assertEquals(1, block.toProto().getPersistentFurnitureListCount());
    }

    @Test
    void sevenThreeClientPutsPlacedFurnitureOnField9() throws Exception {
        // Logged from a 7.3 client saving its realm: the main house arrived on field 9.
        var furniture = new ByteArrayOutputStream();
        var f = CodedOutputStream.newInstance(furniture);
        f.writeUInt32(1, 3750102);
        f.flush();
        var out = new ByteArrayOutputStream();
        var coded = CodedOutputStream.newInstance(out);
        coded.writeByteArray(9, furniture.toByteArray());
        coded.flush();
        var info =
                emu.grasscutter.net.proto.HomeBlockArrangementInfoOuterClass
                        .HomeBlockArrangementInfo.parseFrom(out.toByteArray());
        assertEquals(1, info.getDeployFurniureListCount());
        assertEquals(3750102, info.getDeployFurniureList(0).getFurnitureId());
    }

    private static HomeBlockItem block(byte[] data, String version) {
        return HomeBlockItem.of()
                .blockId(1)
                .unlocked(true)
                .deployFurnitureList(new ArrayList<>())
                .persistentFurnitureList(new ArrayList<>())
                .deployAnimalList(new ArrayList<>())
                .deployNPCList(new ArrayList<>())
                .suiteList(new ArrayList<>())
                .arrangementData(data)
                .arrangementDataVersion(version)
                .build();
    }

    /** One 7.2 deployed furniture entry: field 1 holding a message with furniture id 3750102. */
    private static byte[] legacyBlockBytes() throws Exception {
        var furniture = new ByteArrayOutputStream();
        var f = CodedOutputStream.newInstance(furniture);
        f.writeUInt32(1, 3750102);
        f.flush();
        var out = new ByteArrayOutputStream();
        var coded = CodedOutputStream.newInstance(out);
        coded.writeByteArray(1, furniture.toByteArray());
        coded.flush();
        return out.toByteArray();
    }
}
