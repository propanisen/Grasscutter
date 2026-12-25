package emu.grasscutter.data.excels.fishing;

import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

@ResourceType(name = "FishBaitExcelConfigData.json")
@Getter
@FieldDefaults(level = AccessLevel.PRIVATE)
public class FishBaitData extends GameResource {
    @Getter(onMethod_ = @Override)
    int id;

    List<BaitFeature> featureList;

    /** A feature without a weight does not attract; every bait has the tag of all fish that way. */
    public boolean attracts(int[] fishTags) {
        if (this.featureList == null || fishTags == null) return false;
        for (var feature : this.featureList) {
            if (feature.weight <= 0 || feature.featureTag == 0) continue;
            for (int tag : fishTags) if (tag == feature.featureTag) return true;
        }
        return false;
    }

    @Getter
    public static class BaitFeature {
        private int featureTag;
        private int weight;
    }
}
