package emu.grasscutter.data.excels;

import emu.grasscutter.data.*;
import lombok.Getter;

/** A bounty a city can offer: a region, a difficulty and the reward. */
@ResourceType(name = "HuntingRefreshExcelConfigData.json")
@Getter
public class HuntingRefreshData extends GameResource {
    private int id;
    private int cityId;
    private int regionId;
    private int finishRewardId;
    private String difficulty = "";

    @Override
    public int getId() {
        return id;
    }
}
