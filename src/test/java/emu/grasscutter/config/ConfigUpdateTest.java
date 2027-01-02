package emu.grasscutter.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import emu.grasscutter.utils.JsonUtils;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** An update adds every option the config.json of an older release does not have yet. */
class ConfigUpdateTest {
    private static void collect(JsonObject at, String prefix, TreeSet<String> out) {
        for (var e : at.entrySet()) {
            out.add(prefix + e.getKey());
            if (e.getValue().isJsonObject()) {
                collect(e.getValue().getAsJsonObject(), prefix + e.getKey() + ".", out);
            }
        }
    }

    private static TreeSet<String> options(Object config) {
        var out = new TreeSet<String>();
        collect(JsonParser.parseString(JsonUtils.encode(config)).getAsJsonObject(), "", out);
        return out;
    }

    @Test
    void oldFileGetsEveryOptionAndKeepsItsOwnValues() {
        var old =
                """
                {"version": 12, "server": {"game": {"gameOptions": {
                  "rates": {"mora": 4.0}, "bannerRotation": {"enabled": true, "weeks": 3}}}}}
                """;
        var config = JsonUtils.decode(old, ConfigContainer.class);

        var missing = options(new ConfigContainer());
        missing.removeAll(options(config));
        assertEquals(List.of(), new ArrayList<>(missing));
        var game = config.server.game;
        assertEquals(4.0f, game.gameOptions.rates.mora);
        assertEquals(3, game.gameOptions.bannerRotation.weeks);
        assertEquals(0, game.gameOptions.bannerRotation.hours);
        assertEquals("", game.gameOptions.tower.resetUnit);
    }

    /**
     * config.json is only completed when {@link ConfigContainer#version()} went up. Fails when an
     * option was added: raise the version and replace the list by build/config-options.txt.
     */
    @Test
    void newOptionRaisesTheVersion() throws Exception {
        var now = new ArrayList<String>();
        now.add("version " + ConfigContainer.version());
        now.addAll(options(new ConfigContainer()));
        Files.createDirectories(Path.of("build"));
        Files.write(Path.of("build/config-options.txt"), now);
        try (var in = getClass().getResourceAsStream("/config-options.txt")) {
            assertTrue(in != null, "src/test/resources/config-options.txt is missing");
            var known = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList();
            assertEquals(known, now);
        }
    }
}
