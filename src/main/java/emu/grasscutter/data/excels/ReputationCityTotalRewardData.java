package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import lombok.Getter;

/** A reward for tribes of a city whose reputation is complete. */
@ResourceType(name = "ReputationCityTotalRewardExcelConfigData.json")
@Getter
public class ReputationCityTotalRewardData extends GameResource {
    private int id;

    private int cityId;

    @SerializedName(
            value = "finishedTribes",
            alternate = {"DCNIMOAKBHN"})
    private int finishedTribes;

    private int rewardId;

    @Override
    public int getId() {
        return id;
    }
}
