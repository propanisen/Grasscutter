package emu.grasscutter.game.entity.gadget.chest;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import org.junit.jupiter.api.Test;

class DefaultInteractDropsTest {
    private static final String CRUDE = "SceneObj_Area_Nt_Property_Prop_NataCrudeChest_01";

    @Test
    void everyKindHasATableInEveryRegion() throws Exception {
        var known = new HashSet<String>();
        try (var in =
                new InputStreamReader(
                        getClass().getResourceAsStream("/defaults/data/ChestDrop.json"),
                        StandardCharsets.UTF_8)) {
            for (var row : JsonParser.parseReader(in).getAsJsonArray()) {
                known.add(row.getAsJsonObject().get("index").getAsString());
            }
        }
        for (int city = 0; city <= 9; city++) {
            assertTrue(known.contains(DefaultInteractDrops.moraBoxTag(city)));
            for (var name :
                    new String[] {
                        null,
                        CRUDE,
                        "SceneObj_Chest_Relic",
                        "SearchPoint",
                        "SearchPoint_HasAudio",
                        "SearchPoint_OnWater",
                        "SearchPoint_Rock",
                        "SceneObj_Area_Common_Property_Ani_Prop_SearchPoint_UW_01"
                    }) {
                var tag = DefaultInteractDrops.tag(name, city);
                assertTrue(known.contains(tag), name + " in " + city + ": " + tag);
            }
        }
    }

    @Test
    void boxesAreNotSearchPoints() {
        assertTrue(DefaultInteractDrops.isBox(CRUDE));
        assertTrue(DefaultInteractDrops.isBox("SceneObj_Chest_Relic"));
        assertFalse(DefaultInteractDrops.isBox("SearchPoint_HasAudio"));
        assertFalse(DefaultInteractDrops.isBox(null));
        assertEquals(
                DefaultInteractDrops.moraBoxTag(6), DefaultInteractDrops.tag(CRUDE, 6));
        assertNotEquals(
                DefaultInteractDrops.tag("SearchPoint", 6),
                DefaultInteractDrops.tag("SearchPoint_OnWater", 6));
    }

    @Test
    void theGroupNumberNamesTheRegionOnlyInTheOpenWorld() {
        assertEquals("fontaine", DefaultInteractDrops.regionOfGroup(3, 133401077));
        assertEquals("nodkrai", DefaultInteractDrops.regionOfGroup(3, 133606071));
        assertEquals("snezhnaya", DefaultInteractDrops.regionOfGroup(3, 133701001));
        assertNull(DefaultInteractDrops.regionOfGroup(20218, 133401077));
        assertNull(DefaultInteractDrops.regionOfGroup(3, 910700001));
    }
}
