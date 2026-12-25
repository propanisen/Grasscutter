package emu.grasscutter.game.dungeons;

import static org.junit.jupiter.api.Assertions.assertEquals;

import emu.grasscutter.data.excels.dungeon.DungeonData;
import emu.grasscutter.data.excels.world.WorldLevelData;
import emu.grasscutter.utils.JsonUtils;
import org.junit.jupiter.api.Test;

class DungeonMonsterLevelTest {
    private static final WorldLevelData WORLD_LEVEL_7 =
            JsonUtils.decode("{\"level\":7,\"monsterLevel\":88}", WorldLevelData.class);

    private static DungeonData dungeon(int showLevel, int levelRevise, boolean dynamic) {
        return JsonUtils.decode(
                "{\"id\":1,\"showLevel\":%d,\"levelRevise\":%d,\"isDynamicLevel\":%b}"
                        .formatted(showLevel, levelRevise, dynamic),
                DungeonData.class);
    }

    @Test
    void questDomainFollowsTheWorldLevel() {
        assertEquals(
                81, DungeonManager.levelForMonster(dungeon(16, 15, true), WORLD_LEVEL_7));
    }

    @Test
    void otherDomainsKeepTheirOwnLevel() {
        assertEquals(
                90, DungeonManager.levelForMonster(dungeon(90, 89, false), WORLD_LEVEL_7));
        assertEquals(16, DungeonManager.levelForMonster(dungeon(16, 15, true), null));
    }
}
