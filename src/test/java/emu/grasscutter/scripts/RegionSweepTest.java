package emu.grasscutter.scripts;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.world.Position;
import emu.grasscutter.scripts.constants.ScriptRegionShape;
import emu.grasscutter.scripts.data.SceneRegion;
import org.junit.jupiter.api.Test;

/** A fast glide can cross a small region between two position updates. */
final class RegionSweepTest {
    private static SceneRegion sphere(float x, float y, float z, int radius) {
        var region = new SceneRegion();
        region.shape = ScriptRegionShape.SPHERE;
        region.pos = new Position(x, y, z);
        region.radius = radius;
        return region;
    }

    @Test
    void aGlideThroughTheMarkerBetweenTwoUpdatesCounts() {
        // Amber's flight exam marker 2: radius 5, crossed in one 20 m step.
        var marker = sphere(1855.753f, 251.453f, -1268.8f, 5);
        var before = new Position(1845f, 251f, -1268.8f);
        var after = new Position(1865f, 251f, -1268.8f);
        assertFalse(marker.contains(before));
        assertFalse(marker.contains(after));
        assertTrue(RegionMembershipTick.sweptContains(marker, before, after));
    }

    @Test
    void aPathThatMissesTheRegionDoesNotCount() {
        var marker = sphere(0, 0, 0, 5);
        assertFalse(
                RegionMembershipTick.sweptContains(
                        marker, new Position(-20, 10, 0), new Position(20, 10, 0)));
        assertFalse(RegionMembershipTick.sweptContains(marker, null, new Position(20, 0, 0)));
    }

    @Test
    void aTeleportAcrossTheRegionDoesNotCount() {
        var marker = sphere(0, 0, 0, 5);
        assertFalse(
                RegionMembershipTick.sweptContains(
                        marker, new Position(-500, 0, 0), new Position(500, 0, 0)));
    }
}
