package emu.grasscutter.data.excels.gcg;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** The levels of a card player; the experience leads to the next one. */
@ResourceType(name = "GCGLevelExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgLevelData extends GameResource {
    int level;
    int exp;
    int rewardId;

    @Override
    public int getId() {
        return this.level;
    }
}
