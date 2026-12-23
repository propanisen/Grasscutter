package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import java.util.List;
import lombok.Getter;

/** One act of the Tribal Chronicles. */
@Getter
@ResourceType(name = "TribalQuestChapterExcelConfigData.json")
public class TribalQuestChapterData extends GameResource {
    @Getter(onMethod_ = @Override)
    private int id;

    /** The tribe. */
    private int groupId;

    private int chapterId;
    private int guideQuestId;

    @SerializedName(
            value = "act",
            alternate = {"KDNMANAHGEP"})
    private int act;

    /** Main quests that must be finished before. */
    @SerializedName(
            value = "preMainQuestIds",
            alternate = {"FILEFJOMLOB"})
    private List<Integer> preMainQuestIds;
}
