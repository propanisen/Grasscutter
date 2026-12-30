package emu.grasscutter.data.excels.gcg;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** What can be done in a game besides winning it. */
@ResourceType(name = "GCGChallengeExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgChallengeData extends GameResource {
    int id;
    String type;
    List<String> paramList;
    int progress;

    @Override
    public int getId() {
        return this.id;
    }
}
