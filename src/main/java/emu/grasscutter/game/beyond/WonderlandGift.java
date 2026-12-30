package emu.grasscutter.game.beyond;

import static emu.grasscutter.config.Configuration.*;

import emu.grasscutter.game.mail.Mail;
import emu.grasscutter.game.player.Player;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * One mail per account with the Miliastra currencies. The game earns them with things this server
 * does not have, for example the chronicle level.
 */
public final class WonderlandGift {
    private static final long EXPIRY_SECONDS = 365L * 24 * 60 * 60;

    private WonderlandGift() {}

    /** The other currencies, up to what the bag holds of the smallest of them. */
    private static final int SMALL_AMOUNT = 9999;

    private static final int FESTIVE_KEY = 235;
    private static final int MAX_FESTIVE_KEYS = 2;

    /** The currencies the game counts in large numbers. */
    private static final List<Integer> LARGE = List.of(233, 232, 231, 234);

    private static final List<Integer> SMALL =
            List.of(236, 241, 242, 243, 250001, 250002, 250003, 250011, 250012, 250013);

    /** Raise it when the mail gets more currencies: accounts with an older one get the rest. */
    private static final int VERSION = 2;

    /** Mails the currencies, also to accounts from before this mail existed. */
    public static void sendIfNew(Player player) {
        int amount = GAME_OPTIONS.miliastraStartCurrency;
        var text = GAME_INFO.joinOptions.wonderlandMail;
        var state = player.getBeyondInventory();
        if (amount <= 0 || text == null || state.getGiftMailVersion() >= VERSION) return;
        var had = new HashSet<Integer>();
        if (player.isMiliastraStartCurrencyGiven()) had.addAll(List.of(231, 232));
        if (state.isGiftMailSent()) had.addAll(List.of(231, 232, 233));
        var mail = toMail(text, items(had, amount));
        state.setGiftMailSent(true);
        state.setGiftMailVersion(VERSION);
        player.setMiliastraStartCurrencyGiven(true);
        player.sendMail(mail);
        player.save();
    }

    /** Everything the account did not get from an earlier version of the gift. */
    static List<Mail.MailItem> items(Set<Integer> had, int amount) {
        var items = new ArrayList<Mail.MailItem>();
        for (int id : LARGE) if (!had.contains(id)) items.add(new Mail.MailItem(id, amount));
        items.add(new Mail.MailItem(FESTIVE_KEY, MAX_FESTIVE_KEYS));
        for (int id : SMALL) items.add(new Mail.MailItem(id, Math.min(amount, SMALL_AMOUNT)));
        return items;
    }

    static Mail toMail(
            emu.grasscutter.config.ConfigContainer.JoinOptions.Mail text,
            List<Mail.MailItem> items) {
        var mail = new Mail();
        mail.mailContent.title = text.title;
        mail.mailContent.sender = text.sender;
        mail.mailContent.content = text.content;
        mail.itemList.addAll(items);
        mail.expireTime = Instant.now().getEpochSecond() + EXPIRY_SECONDS;
        mail.importance = 1;
        return mail;
    }
}
