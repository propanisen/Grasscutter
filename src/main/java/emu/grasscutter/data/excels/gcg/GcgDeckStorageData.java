package emu.grasscutter.data.excels.gcg;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** The places for decks and the player level each one waits for. */
@ResourceType(name = "GCGDeckStorageExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgDeckStorageData extends GameResource {
    int id;
    int unlockParam;

    @Override
    public int getId() {
        return this.id;
    }
}
