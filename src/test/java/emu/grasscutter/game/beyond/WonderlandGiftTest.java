package emu.grasscutter.game.beyond;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.config.ConfigContainer;
import org.junit.jupiter.api.Test;

final class WonderlandGiftTest {
    @Test
    void newAccountsGetEveryCurrencyAndOlderOnesTheMissingOnes() {
        var all = WonderlandGift.items(java.util.Set.of(), 1_000_000);
        assertEquals(
                java.util.List.of(
                        233, 232, 231, 234, 235, 236, 241, 242, 243, 250001, 250002, 250003,
                        250011, 250012, 250013),
                all.stream().map(item -> item.itemId).toList());
        assertEquals(1_000_000, all.get(3).itemCount);
        assertEquals(2, all.get(4).itemCount);
        assertEquals(9999, all.get(5).itemCount);
        var older = WonderlandGift.items(java.util.Set.of(231, 232, 233), 5);
        assertEquals(12, older.size());
        assertEquals(234, older.get(0).itemId);
        var mail =
                WonderlandGift.toMail(new ConfigContainer.JoinOptions().wonderlandMail, older);
        assertEquals("Paimon", mail.mailContent.sender);
        assertTrue(mail.mailContent.content.startsWith("Hey Traveler!"));
        assertEquals(5, mail.itemList.get(0).itemCount);
    }
}
