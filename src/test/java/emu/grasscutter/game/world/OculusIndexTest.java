package emu.grasscutter.game.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class OculusIndexTest {
    private static final Map<Integer, Integer> POINTS = Map.of(4001001, 107001);
    private static final Map<Integer, Integer> GADGETS = Map.of(70590086, 107028);

    private static OculusIndex.Oculus parse(String line) {
        return OculusIndex.parse(
                3,
                133001801,
                line,
                p -> POINTS.getOrDefault(p, 0),
                g -> GADGETS.getOrDefault(g, 0));
    }

    @Test
    void aGatherPointGivesItsOculus() {
        var oculus =
                parse(
                        "\t{ config_id = 1826, gadget_id = 70500000, pos = { x = 1214.640, y ="
                                + " 264.661, z = -1454.311 }, rot = { x = 0.000, y = 81.020, z ="
                                + " 0.000 }, level = 15, point_type = 4001001, isOneoff = true,"
                                + " area_id = 2 },");
        assertNotNull(oculus);
        assertEquals(1826, oculus.configId());
        assertEquals(107001, oculus.itemId());
        assertEquals("mondstadt", oculus.region());
        assertEquals("3:133001801:1826", oculus.key());
        assertEquals(-1454.311f, oculus.pos().getZ(), 0.001f);
    }

    @Test
    void anOculusGadgetWithoutPointTypeCounts() {
        var oculus =
                parse(
                        "\t{ config_id = 73001, gadget_id = 70590086, pos = { x = 625.116, y ="
                                + " 444.421, z = 6523.873 }, rot = { x = 0.000, y = 0.000, z ="
                                + " 0.000 }, level = 1, isOneoff = true, area_id = 30 },");
        assertNotNull(oculus);
        assertEquals(107028, oculus.itemId());
        assertEquals("natlan", oculus.region());
    }

    @Test
    void otherGadgetsAndGatherPointsAreSkipped() {
        assertNull(
                parse(
                        "{ config_id = 5, gadget_id = 70500000, pos = { x = 1.0, y = 2.0, z = 3.0 },"
                                + " point_type = 2001 },"));
        assertNull(
                parse(
                        "{ config_id = 5, gadget_id = 70210101, pos = { x = 1.0, y = 2.0, z = 3.0 } },"));
        assertNull(parse("monsters = {"));
    }

    @Test
    void unnamedOculusItemsAreOther() {
        assertEquals("other", OculusIndex.region(107015));
        assertEquals("inazuma", OculusIndex.region(107014));
    }
}
