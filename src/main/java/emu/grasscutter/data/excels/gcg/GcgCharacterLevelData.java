package emu.grasscutter.data.excels.gcg;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** The characters who can be invited to a duel. */
@ResourceType(name = "GCGCharacterLevelExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgCharacterLevelData extends GameResource {
    int id;
    int avatarId;
    int npcId;

    /** Its goals count for every one of the easier games. */
    int normalLevelId;

    int hardLevelId;
    List<Difficulty> normalLevelList;

    /** What the first invitation costs. */
    int costItemId;

    int costCount;
    boolean isNeedUnlock;

    @Override
    public int getId() {
        return this.id;
    }

    /** The easier game at a player's level. */
    public int levelFor(int playerLevel) {
        int best = 0, found = this.normalLevelId;
        for (var difficulty : this.normalLevelList) {
            if (difficulty.gcgLevel > playerLevel || difficulty.gcgLevel < best) continue;
            best = difficulty.gcgLevel;
            found = difficulty.levelId;
        }
        return found;
    }

    public boolean isNormal(int level) {
        return level == this.normalLevelId
                || this.normalLevelList.stream().anyMatch(other -> other.levelId == level);
    }

    @FieldDefaults(level = AccessLevel.PRIVATE)
    @Getter
    public static class Difficulty {
        @SerializedName(value = "gcgLevel", alternate = "DFICOLAJIHP")
        int gcgLevel;

        @SerializedName(value = "levelId", alternate = "KHCKHDELMOK")
        int levelId;
    }
}
