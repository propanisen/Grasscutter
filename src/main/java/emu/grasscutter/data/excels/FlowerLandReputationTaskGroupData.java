package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import java.util.*;
import lombok.Getter;

/** A part of the Selenic Chronicles with its reward. */
@ResourceType(name = "FlowerLandReputationTaskGroupExcelConfigData.json")
@Getter
public class FlowerLandReputationTaskGroupData extends GameResource {
    @SerializedName(
            value = "groupId",
            alternate = {"KFJIECOPANP"})
    private int groupId;

    @SerializedName(
            value = "taskIds",
            alternate = {"LHDCECFAPHG"})
    private List<Integer> taskIds = List.of();

    /** The global quest variable that opens this part, 0 for none. */
    @SerializedName(
            value = "needVariable",
            alternate = {"GAPONIMLKCL"})
    private int needVariable;

    private int rewardId;

    @Override
    public int getId() {
        return groupId;
    }
}
