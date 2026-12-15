package emu.grasscutter.server.packet.recv;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.config.ConfigContainer;
import org.junit.jupiter.api.Test;

class WelcomeMailsTest {
    @Test
    void aNewPlayerAlsoGetsGenesisCrystalsInTheirOwnMail() {
        var mails = HandlerSetPlayerBornDataReq.welcomeMails(new ConfigContainer.JoinOptions());

        assertEquals(2, mails.size());
        assertTrue(mails.get(0).mailContent.content.contains("github.com/propanisen/Grasscutter"));
        assertEquals(201, mails.get(0).itemList.get(0).itemId);
        var crystals = mails.get(1);
        assertEquals("Genesis Crystals for the shop", crystals.mailContent.title);
        assertEquals(203, crystals.itemList.get(0).itemId);
        assertEquals(100_000, crystals.itemList.get(0).itemCount);
        assertFalse(crystals.mailContent.content.contains("github.com"));
    }

    @Test
    void extraMailsCanBeSwitchedOff() {
        var options = new ConfigContainer.JoinOptions();
        options.extraWelcomeMails = new ConfigContainer.JoinOptions.Mail[0];
        assertEquals(1, HandlerSetPlayerBornDataReq.welcomeMails(options).size());
        options.extraWelcomeMails = null;
        assertEquals(1, HandlerSetPlayerBornDataReq.welcomeMails(options).size());
    }
}
