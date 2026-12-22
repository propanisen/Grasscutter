package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import java.util.List;
import lombok.*;
import lombok.experimental.FieldDefaults;

@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
@ResourceType(name = {"HomeworldLevelExcelConfigData.json"})
public class HomeWorldLevelData extends GameResource {

    int level;
    int exp;
    int homeCoinStoreLimit;
    int homeFetterExpStoreLimit;
    int rewardId;

    @SerializedName(
            value = "furnitureMakeSlotCount",
            alternate = {"LBAHLBPKKCH"})
    int furnitureMakeSlotCount;

    int outdoorUnlockBlockCount;
    int freeUnlockModuleCount;
    int deployNpcCount;
    int limitShopGoodsCount;
    List<String> levelFuncs;

    /** Crafting slots of this trust rank. Some 7.3 data packs leave the column out. */
    public int getFurnitureMakeSlotCount() {
        if (this.furnitureMakeSlotCount > 0) return this.furnitureMakeSlotCount;
        return this.level >= 10 ? 15 : this.level;
    }

    @Override
    public int getId() {
        return level;
    }
}
