package emu.grasscutter.data.excels.gcg;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** The guests who come to the tavern for a week. */
@ResourceType(name = "GCGWeekLevelExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgWeekLevelData extends GameResource {
    int id;
    int npcId;

    /** The player's level from which this guest can come. */
    int openGcgLevel;

    /** Better players meet the same guest with a stronger deck. */
    List<Difficulty> levelCondList;

    @Override
    public int getId() {
        return this.id;
    }

    /** The game against this guest at a player's level, or 0. */
    public int levelFor(int playerLevel) {
        int best = 0, found = 0;
        for (var difficulty : this.levelCondList) {
            if (difficulty.gcgLevel > playerLevel || difficulty.gcgLevel < best) continue;
            best = difficulty.gcgLevel;
            found = difficulty.levelId;
        }
        return found;
    }

    @FieldDefaults(level = AccessLevel.PRIVATE)
    @Getter
    public static class Difficulty {
        int gcgLevel;
        int levelId;
    }
}
