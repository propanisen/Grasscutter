package emu.grasscutter.game.avatar;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import emu.grasscutter.utils.FileUtils;

class AvatarExtraLevelHelperTest {
    @Test
    void upgradeRowsAreLoadedByTheFirstLookup() {
        Assumptions.assumeTrue(
                Files.isRegularFile(
                        FileUtils.getResourcePath(
                                "ExcelBinOutput/AvatarExtraLevelExcelConfigData.json")));

        // The character menu is the first caller after a restart; nothing else loads the rows.
        var first = AvatarExtraLevelHelper.findUpgradeRow(90);
        var second = AvatarExtraLevelHelper.findUpgradeRow(95);

        assertNotNull(first);
        assertEquals(95, first.getToLevel());
        assertNotNull(second);
        assertEquals(100, second.getToLevel());
        assertNull(AvatarExtraLevelHelper.findUpgradeRow(100));
    }
}
