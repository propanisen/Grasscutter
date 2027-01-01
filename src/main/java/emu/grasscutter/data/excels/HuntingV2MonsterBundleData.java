package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import java.util.*;
import lombok.Getter;

/** A wanted enemy of Natlan with the traits it always has. */
@ResourceType(name = "HuntingV2MonsterBundleExcelConfigData.json")
@Getter
public class HuntingV2MonsterBundleData extends GameResource {
    private int id;

    private int monsterId;

    @SerializedName(
            value = "affix",
            alternate = {"JPNKMLKCKBK"})
    private List<Integer> affix = List.of();

    @Override
    public int getId() {
        return id;
    }
}
