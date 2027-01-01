package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import lombok.Getter;

/** One quest of the Secret Tsarist Assignment in Snezhnaya. */
@ResourceType(name = "ReputationSnezQuestExcelConfigData.json")
@Getter
public class ReputationSnezQuestData extends GameResource {
    @SerializedName(
            value = "taskId",
            alternate = {"NIJIFPIDGHC"})
    private int taskId;

    private int startQuestId;

    @Override
    public int getId() {
        return taskId;
    }
}
