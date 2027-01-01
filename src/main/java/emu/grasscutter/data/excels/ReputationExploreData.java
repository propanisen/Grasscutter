package emu.grasscutter.data.excels;

import emu.grasscutter.data.*;
import lombok.Getter;

/** Reputation points for a share of a city's land explored. */
@ResourceType(name = "ReputationExploreExcelConfigData.json")
@Getter
public class ReputationExploreData extends GameResource {
    private int exploreId;
    private int cityId;
    private int exploreProgress;
    private int rewardId;

    @Override
    public int getId() {
        return exploreId;
    }
}
