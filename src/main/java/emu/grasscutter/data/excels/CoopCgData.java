package emu.grasscutter.data.excels;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import emu.grasscutter.data.excels.CoopChapterData.CoopCondition;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** A picture of a Hangout Event, unlocked by finishing a point of its chapter. */
@ResourceType(name = "CoopCGExcelConfigData.json")
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class CoopCgData extends GameResource {
    @Getter(onMethod_ = @Override)
    int id;

    int chapterId;
    List<CoopCondition> unlockCond;
}
