package emu.grasscutter.data.excels.gcg;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** The goals of a game and what each of them brings, once. */
@ResourceType(name = "GCGGameRewardExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgGameRewardData extends GameResource {
    int levelId;
    List<Goal> challengeRewardList;
    List<Condition> condList;

    @Override
    public int getId() {
        return this.levelId;
    }

    @FieldDefaults(level = AccessLevel.PRIVATE)
    @Getter
    public static class Goal {
        int challengeId;
        int rewardId;
    }

    @FieldDefaults(level = AccessLevel.PRIVATE)
    @Getter
    public static class Condition {
        String type;
        List<Integer> paramList;
    }
}
