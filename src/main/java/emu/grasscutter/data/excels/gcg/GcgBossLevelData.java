package emu.grasscutter.data.excels.gcg;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** The duels against the cats of the tavern. */
@ResourceType(name = "GCGBossLevelExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgBossLevelData extends GameResource {
    int id;
    int normalLevelId;
    int hardLevelId;

    /** The only kind is the player's level. */
    String unlockCond;

    int unlockParam;

    @Override
    public int getId() {
        return this.id;
    }
}
