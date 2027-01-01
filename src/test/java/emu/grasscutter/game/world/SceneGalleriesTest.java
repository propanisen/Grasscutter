package emu.grasscutter.game.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import emu.grasscutter.game.activity.leylinechallenge.StygianProtocol;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The client's numbers for a gallery: a wrong one leaves its display closed. */
class SceneGalleriesTest {
    private final SceneGalleries.Gallery gallery = new SceneGalleries.Gallery(93401, 4, 10, 70);

    @Test
    void tellsTheClientThatOneStarts() throws Exception {
        assertEquals(
                Map.of(1, 10, 2, 93401, 8, 4, 10, 1, 13, 70),
                StygianProtocol.fields(gallery.started(1)));
    }

    @Test
    void describesARunningOne() throws Exception {
        assertEquals(
                Map.of(3, 4, 4, 2, 8, 70, 12, 1, 14, 10, 15, 93401),
                StygianProtocol.fields(gallery.info(1)));
    }

    @Test
    void leavesOutTheEndOfOneWithoutALimit() throws Exception {
        var endless = new SceneGalleries.Gallery(93401, 4, 10, 0);
        assertEquals(
                Map.of(1, 10, 2, 93401, 8, 4, 10, 1), StygianProtocol.fields(endless.started(1)));
    }
}
