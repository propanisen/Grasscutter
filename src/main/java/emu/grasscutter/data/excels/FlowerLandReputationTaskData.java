package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import java.util.*;
import lombok.Getter;

/** One quest of the Selenic Chronicles in Nod-Krai. */
@ResourceType(name = "FlowerLandReputationTaskExcelConfigData.json")
@Getter
public class FlowerLandReputationTaskData extends GameResource {
    @SerializedName(
            value = "taskId",
            alternate = {"NIJIFPIDGHC"})
    private int taskId;

    private int startQuestId;
    private List<Integer> parentQuestIdList = List.of();
    private List<Integer> preQuestIdList = List.of();

    @SerializedName(
            value = "conditions",
            alternate = {"GIHIAKBCDNC"})
    private List<Condition> conditions = List.of();

    @Override
    public int getId() {
        return taskId;
    }

    /** Values that global quest variables need, written as "variable,value;variable,value". */
    @Getter
    public static class Condition {
        private String type = "";
        private List<String> param = List.of();
    }
}
