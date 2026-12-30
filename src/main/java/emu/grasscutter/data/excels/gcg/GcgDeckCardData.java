package emu.grasscutter.data.excels.gcg;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** The cards a deck can be built from, characters and others. */
@ResourceType(name = "GCGDeckCardExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgDeckCardData extends GameResource {
    int id;
    /** The character that has to be in the deck, or 0. */
    int relatedCharacterId;

    /** Tags the characters of the deck have to bring, once for each entry. */
    List<String> relatedCharacterTagList;

    @Override
    public int getId() {
        return this.id;
    }
}
