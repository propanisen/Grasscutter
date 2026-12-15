package emu.grasscutter.scripts;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

final class ScriptLibKillGroupEntityTest {
    // Fatui hideout (scene 20023): the waypoint markers live in group 220023012, each room's
    // group removes its own marker from there.
    private static final Map<String, String> SCENE =
            Map.of(
                    "12002@220023012", "marker room 2",
                    "12003@220023012", "marker room 5",
                    "12002@220023015", "wrong group");

    private static String lookup(int configId, int groupId) {
        return SCENE.get(configId + "@" + groupId);
    }

    @Test
    void roomGroupRemovesTheMarkerOfTheNamedGroup() {
        assertEquals(
                List.of("marker room 2"),
                ScriptLib.groupEntitiesToKill(220023012, new int[] {12002}, ScriptLibKillGroupEntityTest::lookup));
    }

    @Test
    void missingAndEmptyIdsAreSkipped() {
        assertEquals(
                List.of("marker room 5"),
                ScriptLib.groupEntitiesToKill(
                        220023012, new int[] {0, -1, 99999, 12003}, ScriptLibKillGroupEntityTest::lookup));
    }
}
