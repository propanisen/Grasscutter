package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import lombok.Getter;

/** How many exploration points an area of the map has. */
@ResourceType(name = "ExploreAreaTotalExpExcelConfigData.json")
@Getter
public class ExploreAreaTotalExpData extends GameResource {
    @SerializedName("areaID")
    private int areaId;

    private int totalExp;

    @Override
    public int getId() {
        return areaId;
    }
}
