package emu.grasscutter.game.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class SheerColdTest {

    @Test
    void onlyColdAreasAreReadAndTheirHeightCounts() {
        var areas =
                SheerCold.parse(
                        JsonParser.parseString(
                                """
                                [{"area_id":1,"climateType":"Cold","bottom":100,"top":800,"points":
                                  [{"x":0,"y":0},{"x":10,"y":0},{"x":10,"y":-10},{"x":0,"y":-10}]},
                                 {"area_id":2,"climateType":"TatariRegion","bottom":0,"top":9,
                                  "points":[]}]"""));
        assertEquals(1, areas.size());
        assertTrue(areas.get(0).contains(5, 200, -5));
        assertFalse(areas.get(0).contains(5, 200, 5), "outside the outline");
        assertFalse(areas.get(0).contains(5, 50, -5), "below the area");
    }

    @Test
    void theGaugeFillsInTheColdAndEmptiesOutside() {
        var state = new SheerCold.State();
        long now = 1000;
        for (int i = 0; i <= 10; i++) state.tick(true, 1f, now += 1000);
        assertEquals(10, state.meter, 0.01);
        for (int i = 0; i < 200; i++) state.tick(true, 1f, now += 1000);
        assertEquals(SheerCold.MAX_METER, state.meter);
        for (int i = 0; i < 10; i++) state.tick(false, 1f, now += 1000);
        assertEquals(0, state.meter, 0.01);
    }

    @Test
    void warmthEmptiesTheGaugeAndHoldsTheColdOff() {
        var state = new SheerCold.State();
        state.meter = 50;
        state.tick(true, 1f, 1000);
        state.report(-5, 1100);
        state.tick(true, 1f, 2000);
        assertEquals(45, state.meter, 0.01);
        state.tick(true, 1f, 3000);
        assertEquals(46, state.meter, 0.01);
    }

    @Test
    void mealsIceAndWaterChangeTheRise() {
        assertEquals(1f, SheerCold.riseRatio(0, false, false), 0.001);
        assertEquals(0.5f, SheerCold.riseRatio(500203, false, false), 0.001);
        assertEquals(3f, SheerCold.riseRatio(0, true, false), 0.001);
        assertEquals(2.5f, SheerCold.riseRatio(500203, true, false), 0.001);
        assertEquals(2.8f, SheerCold.riseRatio(0, false, true), 0.001);
    }
}
