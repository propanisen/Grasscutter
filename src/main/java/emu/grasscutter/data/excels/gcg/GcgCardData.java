package emu.grasscutter.data.excels.gcg;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** Every card of the card game except the characters, also statuses and summons. */
@ResourceType(name = "GCGCardExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgCardData extends GameResource {
    int id;
    String cardType;
    /** The number shown on the card. */
    String tokenToShow;

    List<Integer> skillList;
    List<String> tagList;

    @Override
    public int getId() {
        return this.id;
    }
}
