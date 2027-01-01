package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import java.util.*;
import lombok.Getter;

/** A place in Natlan where a wanted enemy can be called. */
@ResourceType(name = "HuntingV2RegionExcelConfigData.json")
@Getter
public class HuntingV2RegionData extends GameResource {
    private int id;

    private int cityId;

    private List<Float> centerPosList = List.of();

    /** A hunt ends this far from the centre. */
    @SerializedName(
            value = "leaveRadius",
            alternate = {"KEDLFALCFIJ"})
    private int leaveRadius;

    @SerializedName(
            value = "bundleIds",
            alternate = {"KJDBLGILFJJ"})
    private List<Integer> bundleIds = List.of();

    private int groupId;

    @Override
    public int getId() {
        return id;
    }
}
