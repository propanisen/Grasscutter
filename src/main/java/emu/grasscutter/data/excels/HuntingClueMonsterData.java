package emu.grasscutter.data.excels;

import emu.grasscutter.data.*;
import lombok.Getter;

/** An enemy at a clue of a bounty. */
@ResourceType(name = "HuntingClueMonsterExcelConfigData.json")
@Getter
public class HuntingClueMonsterData extends GameResource {
    private int configId;
    private int monsterId;
    private int monsterGroupId;

    @Override
    public int getId() {
        return configId;
    }
}
