package emu.grasscutter.data.excels.gcg;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** Other looks for the cards. */
@ResourceType(name = "GCGCardFaceExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgCardFaceData extends GameResource {
    int id;
    int cardId;
    int itemId;
    String cardFaceType;

    @Override
    public int getId() {
        return this.id;
    }
}
