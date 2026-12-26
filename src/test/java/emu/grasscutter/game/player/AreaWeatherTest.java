package emu.grasscutter.game.player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import emu.grasscutter.data.excels.world.WeatherData;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.utils.JsonUtils;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AreaWeatherTest {
    private static final String AREAS =
            """
            [{"area_id": 1000, "points": [{"x": 0, "y": 0}, {"x": 100, "y": 0},
                                          {"x": 100, "y": 100}, {"x": 0, "y": 100}]},
             {"area_id": 2, "isUseHeightBorder": true, "bottom": 10, "top": 20,
              "points": [{"x": 0, "y": 0}, {"x": 50, "y": 0}, {"x": 50, "y": 50}, {"x": 0, "y": 50}]},
             {"area_id": 77, "points": []}]
            """;

    private static WeatherData weather(int id, int priority) {
        return JsonUtils.decode(
                "{\"areaID\": " + id + ", \"sceneID\": 3, \"priority\": " + priority + "}",
                WeatherData.class);
    }

    @Test
    void theHighestPriorityThatIsOnWins() {
        var areas =
                AreaWeather.parse(
                        JsonParser.parseString(AREAS),
                        Map.of(1000, weather(1000, 5), 2, weather(2, 100)));
        assertEquals(2, areas.size());
        assertEquals(2, AreaWeather.areaAt(areas, new Position(25, 15, 25), id -> true));
        assertEquals(1000, AreaWeather.areaAt(areas, new Position(25, 15, 25), id -> id != 2));
        // Above the height of the inner area, beside it, and outside of both.
        assertEquals(1000, AreaWeather.areaAt(areas, new Position(25, 30, 25), id -> true));
        assertEquals(1000, AreaWeather.areaAt(areas, new Position(75, 15, 75), id -> true));
        assertEquals(0, AreaWeather.areaAt(areas, new Position(150, 15, 25), id -> true));
    }

    @Test
    void weatherOfAQuestStays() {
        assertTrue(AreaWeather.mayReplace(0, false, 0, 3));
        assertTrue(AreaWeather.mayReplace(1, false, 3, 3));
        assertTrue(AreaWeather.mayReplace(2003, true, 3, 3));
        assertTrue(AreaWeather.mayReplace(10004, false, 1059, 3));
        assertFalse(AreaWeather.mayReplace(4, false, 3, 3));
    }

    @Test
    void readsTheSwitchesOfAQuestStep() {
        assertEquals(Map.of(4037, false, 4038, true), AreaWeather.readSwitches("4037;4038", "0;1"));
        assertTrue(AreaWeather.readSwitches("4037;4038", "0").isEmpty());
    }
}
