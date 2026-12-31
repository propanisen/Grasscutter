package emu.grasscutter.data.excels.codex;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import emu.grasscutter.data.excels.monster.MonsterData;
import lombok.Getter;

@ResourceType(name = {"AnimalCodexExcelConfigData.json"})
@Getter
public class CodexAnimalData extends GameResource {
    @SerializedName(
            value = "id",
            alternate = {"Id"})
    @Getter(onMethod_ = @Override)
    private int id;

    private String type;
    private int describeId;
    private int sortOrder;

    @SerializedName(
            value = "countType",
            alternate = {"OCCLHPBCDGL"})
    private CountType countType;

    public enum CountType {
        CODEX_COUNT_TYPE_KILL,
        CODEX_COUNT_TYPE_CAPTURE,
        CODEX_COUNT_TYPE_FISH
    }

    /**
     * The archive entry of a monster, or null. The archive holds one id per creature; its other
     * variants (3574 monsters, 593 entries) belong to it by their description.
     */
    public static CodexAnimalData of(MonsterData monster) {
        if (monster == null) return null;
        var entries = GameData.getCodexAnimalDataMap();
        var own = entries.get(monster.getId());
        if (own != null || monster.getDescribeId() == 0) return own;
        for (var entry : entries.values())
            if (entry.getDescribeId() == monster.getDescribeId()) return entry;
        return null;
    }
}
