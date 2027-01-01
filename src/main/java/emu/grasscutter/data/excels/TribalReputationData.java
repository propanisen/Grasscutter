package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import java.util.List;
import lombok.Getter;

/** A tribe of Natlan with a reputation. The resource pack calls the tribe's number "level". */
@ResourceType(name = "TribalReputationExcelConfigData.json")
@Getter
public class TribalReputationData extends GameResource {
    @SerializedName(
            value = "tribeId",
            alternate = {"level"})
    private int tribeId;

    private int cityId;
    /** The item that stands for reputation points; rewards give them as this item. */
    private int virtualItemId;

    private List<Integer> exploreAreaVec = List.of();

    /** The rewards of a bounty: easy, medium and hard. */
    @SerializedName(
            value = "huntingRewardIds",
            alternate = {"BDDEELLAEFO"})
    private List<Integer> huntingRewardIds = List.of();

    @SerializedName(
            value = "donationRewardId",
            alternate = {"GJCNNPEEMMO"})
    private int donationRewardId;

    @Override
    public int getId() {
        return tribeId;
    }
}
