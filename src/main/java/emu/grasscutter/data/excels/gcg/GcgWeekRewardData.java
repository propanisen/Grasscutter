package emu.grasscutter.data.excels.gcg;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** What the guests of a week bring, by the player's level. */
@ResourceType(name = "GCGWeekRewardExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgWeekRewardData extends GameResource {
    int gcgLevel;

    @SerializedName(value = "rewardList", alternate = "PPILLAAKFOA")
    List<Reward> rewardList;

    @Override
    public int getId() {
        return this.gcgLevel;
    }

    @FieldDefaults(level = AccessLevel.PRIVATE)
    @Getter
    public static class Reward {
        int itemId;

        /** For one guest; the limit for a week is four times as high. */
        @SerializedName(value = "guestCount", alternate = "NIEOALBMDMB")
        int guestCount;

        @SerializedName(value = "weekLimit", alternate = "BKNLLENHINF")
        int weekLimit;
    }
}
