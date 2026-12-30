package emu.grasscutter.data.excels.gcg;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.GameResource;
import emu.grasscutter.data.ResourceType;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.experimental.FieldDefaults;

/** The skills of the cards. */
@ResourceType(name = "GCGSkillExcelConfigData.json")
@FieldDefaults(level = AccessLevel.PRIVATE)
@Getter
public class GcgSkillData extends GameResource {
    @SerializedName(value = "id", alternate = "Id")
    int id;

    List<String> skillTagList;

    @Override
    public int getId() {
        return this.id;
    }
}
