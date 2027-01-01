package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import emu.grasscutter.data.common.ItemParamData;
import java.util.*;
import lombok.Getter;

/** Goods a tribe of Natlan can ask for. */
@ResourceType(name = "ReputationDonationExcelConfigData.json")
@Getter
public class ReputationDonationData extends GameResource {
    @SerializedName(
            value = "donationId",
            alternate = {"NMKCNNOBOPH"})
    private int donationId;

    private int cityId;

    @SerializedName(
            value = "weight",
            alternate = {"NMEOHDOJEIN"})
    private int weight;

    private List<ItemParamData> costItemList = List.of();

    @Override
    public int getId() {
        return donationId;
    }
}
