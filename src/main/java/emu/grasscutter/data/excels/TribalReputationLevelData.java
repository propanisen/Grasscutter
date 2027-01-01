package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import lombok.Getter;

/** One reputation level of a tribe. The ids run on through all tribes, a tribe's first is level 0. */
@ResourceType(name = "TribalReputationLevelExcelConfigData.json")
@Getter
public class TribalReputationLevelData extends GameResource {
    @Getter(onMethod_ = @Override)
    private int id;

    @SerializedName(
            value = "tribeId",
            alternate = {"level"})
    private int tribeId;

    /** Points from this level to the next; 0 on the last level. */
    private int nextLevelExp;

    private int rewardId;
}
