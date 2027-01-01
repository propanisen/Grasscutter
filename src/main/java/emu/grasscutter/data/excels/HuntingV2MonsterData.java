package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import java.util.*;
import lombok.Getter;

/** A wanted enemy of Natlan at one difficulty. */
@ResourceType(name = "HuntingV2MonsterExcelConfigData.json")
@Getter
public class HuntingV2MonsterData extends GameResource {
    private int id;

    @SerializedName(
            value = "bundleId",
            alternate = {"JPEMAICLDED"})
    private int bundleId;

    /** Empty for the easiest one. */
    private String difficulty = "";

    private int limitTime;

    @SerializedName(
            value = "affix",
            alternate = {"JPNKMLKCKBK"})
    private List<Integer> affix = List.of();

    @Override
    public int getId() {
        return id;
    }
}
