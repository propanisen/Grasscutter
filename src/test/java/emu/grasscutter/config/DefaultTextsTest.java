package emu.grasscutter.config;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** config.json keeps the welcome texts of the release it was created with. */
class DefaultTextsTest {
    private static final String OLD_MAIL_START =
            "Hi Traveler!\n\nWelcome to Grasscutter 7.2.0, a free and open-source server for the game"
                    + " in version 7.2, made by propani. It is built for playing the story.\n\n";

    @Test
    void textsOfAnOlderReleaseAreReplaced() {
        var fresh = new ConfigContainer().server.game;
        var config = new ConfigContainer();
        var join = config.server.game.joinOptions;
        join.welcomeMessage = join.welcomeMessage.replace("7.3.0", "7.2.0");
        join.welcomeMail.title = "Welcome to Grasscutter 7.2.0";
        String mail = join.welcomeMail.content;
        join.welcomeMail.content =
                OLD_MAIL_START + mail.substring(mail.indexOf("Found something broken?"));
        config.server.game.serverAccount.signature = "Welcome to Grasscutter 7.2.0";

        assertTrue(ConfigContainer.refreshDefaultTexts(config));
        assertEquals(fresh.joinOptions.welcomeMessage, join.welcomeMessage);
        assertEquals(fresh.joinOptions.welcomeMail.title, join.welcomeMail.title);
        assertEquals(fresh.joinOptions.welcomeMail.content, join.welcomeMail.content);
        assertEquals(fresh.serverAccount.signature, config.server.game.serverAccount.signature);
        assertFalse(ConfigContainer.refreshDefaultTexts(config));
    }

    @Test
    void ownTextsStay() {
        var config = new ConfigContainer();
        var join = config.server.game.joinOptions;
        join.welcomeMessage = "Welcome to my server, it runs Grasscutter 7.2.0";
        join.welcomeMail.title = "Hello";
        join.welcomeMail.content = "Hi Traveler!\n\nMy own mail.";

        assertFalse(ConfigContainer.refreshDefaultTexts(config));
        assertEquals("Welcome to my server, it runs Grasscutter 7.2.0", join.welcomeMessage);
        assertEquals("Hi Traveler!\n\nMy own mail.", join.welcomeMail.content);
    }
}
