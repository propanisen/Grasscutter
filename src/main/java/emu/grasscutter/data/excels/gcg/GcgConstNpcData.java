package emu.grasscutter.data.excels.gcg;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** The regulars of the tavern. */
@ResourceType(name = "GCGSceneConstNpcExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgConstNpcData extends GameResource {
    int id;
    int npcId;
    int levelId;

    @Override
    public int getId() {
        return this.id;
    }
}
