package emu.grasscutter.data.excels.gcg;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** What a character card brings after enough won duels. */
@ResourceType(name = "GCGProficiencyRewardExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgProficiencyRewardData extends GameResource {
    int cardId;
    List<Step> proficiencyRewardList;

    @Override
    public int getId() {
        return this.cardId;
    }

    @FieldDefaults(level = AccessLevel.PRIVATE)
    @Getter
    public static class Step {
        int proficiency;
        int rewardId;
    }
}
