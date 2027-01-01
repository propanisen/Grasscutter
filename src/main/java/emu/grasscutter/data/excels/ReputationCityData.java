package emu.grasscutter.data.excels;

import emu.grasscutter.data.*;
import java.util.List;
import lombok.Getter;

/** A city with a reputation: Mondstadt, Liyue, Inazuma, Sumeru and Fontaine. */
@ResourceType(name = "ReputationCityExcelConfigData.json")
@Getter
public class ReputationCityData extends GameResource {
    private int cityId;
    /** The item that stands for reputation points; rewards give them as this item. */
    private int virtualItemId;

    /** The areas of the map that count for the city's exploration. */
    private List<Integer> exploreAreaVec = List.of();

    @Override
    public int getId() {
        return cityId;
    }
}
