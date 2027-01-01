package emu.grasscutter.data.excels;

import emu.grasscutter.data.*;
import java.util.List;
import lombok.Getter;

/** A wanted enemy of a bounty and the cities that look for it. */
@ResourceType(name = "HuntingMonsterExcelConfigData.json")
@Getter
public class HuntingMonsterData extends GameResource {
    private int configId;
    private int monsterId;
    /** Empty for the easiest bounties. */
    private String difficulty = "";

    private int limitTime;
    /** How many clues lead to it; 0 when its place is known from the start. */
    private int searchPointNum;

    private List<Integer> cityList = List.of();
    private List<Integer> affix = List.of();
    /** The extra parts of the place's script that belong to this enemy. */
    private List<Integer> suiteId = List.of();
    /** The ground it needs; empty for any. */
    private String createPosType = "";

    @Override
    public int getId() {
        return configId;
    }
}
