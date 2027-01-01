package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import lombok.Getter;

/** One merchant: the city they belong to and when their Mora prices drop. */
@ResourceType(name = "ShopExcelConfigData.json")
@Getter
public class ShopExcelData extends GameResource {
    private int shopId;

    private int cityId;

    /** The share of the Mora price that is left, in percent. 0 without a discount. */
    private int scoinDiscountRate;

    /** The city level the discount needs. */
    private int cityDiscountLevel;

    /** How many tribes have to be at their last level. */
    @SerializedName(
            value = "discountTribes",
            alternate = {"PCPEDGBOIFJ"})
    private int discountTribes;

    /** The quest step that has to be finished. */
    @SerializedName(
            value = "discountQuest",
            alternate = {"IHEPEBGALJM"})
    private int discountQuest;

    @Override
    public int getId() {
        return shopId;
    }
}
