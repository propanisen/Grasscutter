package emu.grasscutter.game.dungeons.fallback;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

final class MissingDomainFallbackWavesTest {
    private static final int[][] WAVES = {{1001, 1002}, {1003}};

    @Test
    void aGroupWithEveryWaveMonsterFits() {
        assertTrue(
                MissingDomainFallbackManager.wavesFit(
                        WAVES, Map.of(1001, "a", 1002, "b", 1003, "c", 1004, "d")));
    }

    @Test
    void aGroupOfAnotherLayoutDoesNotFit() {
        // Open-Shen-Resources' 240666001 holds the start key 1001 and no monsters.
        assertFalse(MissingDomainFallbackManager.wavesFit(WAVES, Map.of()));
        assertFalse(MissingDomainFallbackManager.wavesFit(WAVES, Map.of(1001, "a", 1002, "b")));
        assertFalse(MissingDomainFallbackManager.wavesFit(WAVES, null));
    }
}
