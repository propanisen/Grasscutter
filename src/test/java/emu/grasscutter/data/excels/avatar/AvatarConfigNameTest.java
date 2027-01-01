package emu.grasscutter.data.excels.avatar;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class AvatarConfigNameTest {
    @Test
    void theWonderlandFiguresHaveTheirAbilitiesUnderAnotherName() {
        assertEquals("LittleIdolBoy", AvatarData.configName(10000117, "MannequinBoy"));
        assertEquals("LittleIdolGirl", AvatarData.configName(10000118, "MannequinGirl"));
        assertEquals("Ayaka", AvatarData.configName(10000002, "Ayaka"));
    }
}
