package emu.grasscutter.data.excels.fishing;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import java.util.List;
import java.util.Map;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** A fishing spot. */
@ResourceType(name = "FishPoolExcelConfigData.json")
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FishPoolData extends GameResource {
    @Getter(onMethod_ = @Override)
    int id;

    int maxNum;
    List<Integer> stockList;

    /** Stock of the pool's ornamental fish. */
    Map<Integer, Integer> stockGuarantee;

    String abilityGroup;
    String teamAbilityGroup;
}
