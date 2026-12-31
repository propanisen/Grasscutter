package emu.grasscutter.scripts;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.player.PlayerProgress;
import org.junit.jupiter.api.Test;

/** What the scripts keep for a player: chain levels and permanent play records. */
final class ScriptPlayRecordTest {
    @Test
    void recordsAndChainLevelsAreKeptPerName() {
        var progress = new PlayerProgress();
        assertEquals(0, progress.getPlayRecord("Permanent_SumeruNurseryPlay_LevelCount"));
        progress.setPlayRecord("Permanent_SumeruNurseryPlay_LevelCount", 5);
        assertEquals(5, progress.getPlayRecord("Permanent_SumeruNurseryPlay_LevelCount"));
        progress.setPlayRecord("Permanent_SumeruNurseryPlay_LevelCount", 0);
        assertEquals(0, progress.getPlayRecord("Permanent_SumeruNurseryPlay_LevelCount"));

        assertTrue(progress.getScriptChainLevels().isEmpty());
        progress.setScriptChainLevel(100004, 1);
        progress.setScriptChainLevel(100004, 2);
        assertEquals(java.util.Map.of(100004, 2), progress.getScriptChainLevels());
    }

    @Test
    void accountsSavedBeforeTheFieldsExistedStartEmpty() throws Exception {
        var progress = new PlayerProgress();
        for (var name : new String[] {"scriptChainLevels", "playRecords"}) {
            var field = PlayerProgress.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(progress, null);
        }
        assertTrue(progress.getScriptChainLevels().isEmpty());
        assertEquals(0, progress.getPlayRecord("x"));
        progress.setScriptChainLevel(100006, 1);
        progress.setPlayRecord("x", 1);
        assertEquals(1, progress.getPlayRecord("x"));
    }

    @Test
    void scriptsTellTheWaveriderAndSorushApart() {
        assertEquals(2, ScriptLib.vehicleType(45001001));
        assertEquals(3, ScriptLib.vehicleType(45002001));
        assertEquals(0, ScriptLib.vehicleType(45003010));
    }
}
