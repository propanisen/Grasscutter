package emu.grasscutter.data.excels.fishing;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import java.util.Map;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** Which fish a pool holds, by day, by night or at any time. */
@ResourceType(name = "FishStockExcelConfigData.json")
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FishStockData extends GameResource {
    @Getter(onMethod_ = @Override)
    int id;

    String type;
    Map<Integer, Integer> fishWeight;

    public boolean isActive(boolean night) {
        if (this.type == null) return true;
        return switch (this.type) {
            case "FISH_STOCK_TYPE_DAY" -> !night;
            case "FISH_STOCK_TYPE_NIGHT" -> night;
            default -> true;
        };
    }
}
