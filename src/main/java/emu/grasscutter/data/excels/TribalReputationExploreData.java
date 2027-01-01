package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import lombok.Getter;

/** Reputation points for a share of a tribe's land explored. */
@ResourceType(name = "TribalReputationExploreExcelConfigData.json")
@Getter
public class TribalReputationExploreData extends GameResource {
    private int exploreId;

    @SerializedName(
            value = "tribeId",
            alternate = {"level"})
    private int tribeId;

    private int exploreProgress;

    private int rewardId;

    @Override
    public int getId() {
        return exploreId;
    }
}
