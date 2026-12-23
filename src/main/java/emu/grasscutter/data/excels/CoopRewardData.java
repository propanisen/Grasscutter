package emu.grasscutter.data.excels;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import emu.grasscutter.data.excels.CoopChapterData.CoopCondition;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** A gift of a Hangout Event for the number of endings seen in its chapter. */
@ResourceType(name = "CoopRewardExcelConfigData.json")
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CoopRewardData extends GameResource {
    @Getter(onMethod_ = @Override)
    int id;

    int chapterId;
    int rewardId;
    List<CoopCondition> rewardCond;
}
