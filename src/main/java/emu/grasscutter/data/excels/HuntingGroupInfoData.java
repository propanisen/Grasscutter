package emu.grasscutter.data.excels;

import emu.grasscutter.data.*;
import java.util.List;
import lombok.Getter;

/** What a bounty place is for: a clue or the enemy itself. */
@ResourceType(name = "HuntingGroupInfoExcelConfigData.json")
@Getter
public class HuntingGroupInfoData extends GameResource {
    private int groupId;
    /** Empty for a clue to be picked up. */
    private String pointType = "";

    private String posType = "";
    /** The groups of enemies that can guard the clue. */
    private List<Integer> refIndex = List.of();

    @Override
    public int getId() {
        return groupId;
    }
}
