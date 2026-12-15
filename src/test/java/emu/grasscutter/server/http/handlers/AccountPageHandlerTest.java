package emu.grasscutter.server.http.handlers;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.server.http.handlers.AccountPageHandler.Result;
import org.junit.jupiter.api.Test;

class AccountPageHandlerTest {
    @Test
    void newPasswordsAreChecked() {
        assertEquals(Result.SHORT_PASSWORD, AccountPageHandler.checkNewPassword("12345", "12345"));
        assertEquals(Result.SHORT_PASSWORD, AccountPageHandler.checkNewPassword(null, null));
        String tooLong = "x".repeat(AccountPageHandler.MAX_PASSWORD + 1);
        assertEquals(Result.LONG_PASSWORD, AccountPageHandler.checkNewPassword(tooLong, tooLong));
        assertEquals(Result.MISMATCH, AccountPageHandler.checkNewPassword("secret1", "secret2"));
        assertEquals(Result.OK, AccountPageHandler.checkNewPassword("secret1", "secret1"));
    }

    @Test
    void oneAddressCreatesAtMostThreeAccountsPerHour() {
        AccountPageHandler.resetLimits();
        long now = 1_000_000L;
        for (int i = 0; i < AccountPageHandler.CREATIONS_PER_HOUR; i++) {
            assertTrue(AccountPageHandler.allowCreation("1.2.3.4", now + i));
        }
        assertFalse(AccountPageHandler.allowCreation("1.2.3.4", now + 10));
        assertTrue(AccountPageHandler.allowCreation("5.6.7.8", now + 10));
        assertTrue(AccountPageHandler.allowCreation("1.2.3.4", now + 3_600_000L));
        AccountPageHandler.resetLimits();
    }

    @Test
    void thePageHasBothFormsInEveryLanguage() {
        String html = AccountPage.HTML;
        assertTrue(html.contains("action=\"/account/register\""));
        assertTrue(html.contains("action=\"/account/password\""));
        for (Result r : Result.values()) {
            if (r == Result.OK) continue;
            assertEquals(
                    15,
                    count(html, r.name() + ":"),
                    r.name() + " needs a text in all 15 languages");
        }
    }

    private static int count(String text, String part) {
        int n = 0;
        for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + 1)) n++;
        return n;
    }

    @Test
    void theLoginWindowLinksLandOnThePage() {
        assertEquals("/login-platform/mobile.html", AccountPageHandler.ANDROID_LOGIN_PLATFORM);
        assertEquals("/login-platform/index.html", AccountPageHandler.PC_LOGIN_PLATFORM);
        assertTrue(AccountPage.HTML.contains("location.hash"));
    }
}
