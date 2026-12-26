package emu.grasscutter.game.world;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import emu.grasscutter.game.props.SceneType;
import org.junit.jupiter.api.Test;

class TeleportLoadingTest {
    private static final Position MONDSTADT = new Position(2647, 263, 177);

    @Test
    void aFarPlaceInTheOpenWorldIsLoadedFirst() {
        var tsurumi = new Position(-6048, 208, -2810);
        assertTrue(World.needsLoading(SceneType.SCENE_WORLD, MONDSTADT, tsurumi));
        assertFalse(World.needsLoading(SceneType.SCENE_DUNGEON, MONDSTADT, tsurumi));
    }

    @Test
    void aFewStepsAreADirectMove() {
        var near = new Position(2690, 263, 177);
        assertFalse(World.needsLoading(SceneType.SCENE_WORLD, MONDSTADT, near));
        assertFalse(World.needsLoading(SceneType.SCENE_WORLD, MONDSTADT, null));
    }
}
