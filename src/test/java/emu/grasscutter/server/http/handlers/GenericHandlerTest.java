package emu.grasscutter.server.http.handlers;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class GenericHandlerTest {
    @Test
    void loginWindowOffersNoThirdPartyLogins() {
        var data =
                JsonParser.parseString(GenericHandler.SHIELD_CONFIG)
                        .getAsJsonObject()
                        .getAsJsonObject("data");
        assertTrue(data.getAsJsonArray("thirdparty").isEmpty());
        assertTrue(data.getAsJsonObject("thirdparty_login_configs").isEmpty());
        assertFalse(data.get("guest").getAsBoolean());
    }

    @Test
    void registeringIsOnForEveryClient() {
        assertTrue(GenericHandler.SHIELD_CONFIG.contains("\"disable_regist\":false"));
    }
}
