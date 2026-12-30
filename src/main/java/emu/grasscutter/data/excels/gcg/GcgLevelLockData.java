package emu.grasscutter.data.excels.gcg;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** The duels without which a card player gets no further. */
@ResourceType(name = "GCGLevelLockExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgLevelLockData extends GameResource {
    int levelId;
    /** Where the levels end before this quest is done. */
    int unlockLevel;

    int unlockMainQuestId;

    @Override
    public int getId() {
        return this.levelId;
    }
}
