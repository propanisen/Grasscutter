package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import java.util.*;
import lombok.Getter;

/** A part of the Secret Tsarist Assignment. Its reward comes with its last quest. */
@ResourceType(name = "ReputationSnezStageExcelConfigData.json")
@Getter
public class ReputationSnezStageData extends GameResource {
    private int stageId;

    @SerializedName(
            value = "taskIds",
            alternate = {"LHDCECFAPHG"})
    private List<Integer> taskIds = List.of();

    @Override
    public int getId() {
        return stageId;
    }
}
