package emu.grasscutter.data.excels.fishing;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** A kind of fish: the animal swimming in the pool and what catching it gives. */
@ResourceType(name = "FishExcelConfigData.json")
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FishData extends GameResource {
    @Getter(onMethod_ = @Override)
    int id;

    int monsterId;
    int itemId;
    int rewardId;

    /** Only ornamental fish have one. */
    int fishCateId;

    int initPose;
    int biteTimeout;
    float attractRange;

    public boolean isOrnamental() {
        return this.fishCateId != 0;
    }

    /** Whether the bait has a feature that this fish looks for. */
    public boolean likes(FishBaitData bait) {
        var monster = GameData.getMonsterDataMap().get(this.monsterId);
        if (bait == null || monster == null) return false;
        var tags = GameData.getFeatureTagGroupDataMap().get(monster.getFeatureTagGroupID());
        return tags != null && bait.attracts(tags.getTagIds());
    }
}
