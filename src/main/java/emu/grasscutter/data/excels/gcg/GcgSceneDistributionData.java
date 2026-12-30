package emu.grasscutter.data.excels.gcg;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** Which places of the tavern are taken at the same time. */
@ResourceType(name = "GCGSceneDistributionExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgSceneDistributionData extends GameResource {
    int id;

    /** Pairs of seats at the same tables. */
    @SerializedName(value = "regularPlaces", alternate = "ANAMDHGNCEJ")
    List<Integer> regularPlaces;

    @SerializedName(value = "guestPlaces", alternate = "PHMANODCJEL")
    List<Integer> guestPlaces;

    @Override
    public int getId() {
        return this.id;
    }
}
