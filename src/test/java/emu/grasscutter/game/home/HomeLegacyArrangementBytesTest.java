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
