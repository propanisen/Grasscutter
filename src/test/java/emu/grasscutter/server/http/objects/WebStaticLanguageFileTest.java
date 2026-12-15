package emu.grasscutter.server.http.objects;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class WebStaticLanguageFileTest {
    @Test
    void regionQualifiedNamesFallBackToTheBundledLanguage() {
        assertEquals("de.json", WebStaticVersionResponse.bundledFile("de-de.json"));
        assertEquals("en.json", WebStaticVersionResponse.bundledFile("en-us.json"));
        assertEquals("ja.json", WebStaticVersionResponse.bundledFile("ja-jp.json"));
        assertEquals("zh-cn.json", WebStaticVersionResponse.bundledFile("zh-cn.json"));
        assertEquals("zh-tw.json", WebStaticVersionResponse.bundledFile("zh-tw.json"));
        assertEquals("de.json", WebStaticVersionResponse.bundledFile("de.json"));
        assertEquals("version.json", WebStaticVersionResponse.bundledFile("version.json"));
    }

    @Test
    void everyLanguageHasTheAndroidLogoutQuestion() throws Exception {
        for (String lang :
                new String[] {
                    "de", "en", "es", "fr", "id", "ja", "ko", "pt", "ru", "th", "vi", "zh-cn",
                    "zh-tw"
                }) {
            try (var in =
                    WebStaticVersionResponse.class.getResourceAsStream(
                            "/webstatic/" + lang + ".json")) {
                var json =
                        JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                                .getAsJsonObject();
                assertFalse(json.get("combo_account_ensure_logout").getAsString().isBlank(), lang);
            }
        }
    }
}
