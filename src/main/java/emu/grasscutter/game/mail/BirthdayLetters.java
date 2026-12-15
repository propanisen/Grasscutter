package emu.grasscutter.game.mail;

import static emu.grasscutter.config.Configuration.GAME_OPTIONS;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.DataLoader;
import emu.grasscutter.game.mail.Mail.MailContent;
import emu.grasscutter.game.mail.Mail.MailItem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.utils.Utils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Mails the letters characters send on their birthday.
 *
 * <p>The letters live in data/BirthdayLetters.json, one entry per letter with its day, sender, text
 * and gifts. Every player gets the letters of the current game day once, when the daily reset runs
 * (at login or after 4:00). A birthday on 29 February is sent on the 28th in other years.
 */
public final class BirthdayLetters {
    static final String FILE = "BirthdayLetters.json";

    /** Letters stay in the mailbox for a year, like the official ones. */
    static final long EXPIRY_SECONDS = 365L * 24 * 60 * 60;

    private static volatile List<Letter> letters;

    private BirthdayLetters() {}

    /** One letter of data/BirthdayLetters.json. */
    public static class Letter {
        public int month;
        public int day;
        public String sender;
        public String title;
        public String content;
        public List<Gift> items = List.of();
    }

    public static class Gift {
        public int itemId;
        public int count;
    }

    /** Sends today's letters, unless the player already got them today. */
    public static void sendToday(Player player, LocalDate today) {
        if (!GAME_OPTIONS.birthdayMail.characterLetters) return;
        var key = today.toString();
        if (key.equals(player.getLastBirthdayLettersDay())) return;
        player.setLastBirthdayLettersDay(key);

        for (var letter : lettersFor(all(), today)) {
            player.sendMail(toMail(letter));
        }
    }

    static List<Letter> lettersFor(List<Letter> letters, LocalDate today) {
        var result = new ArrayList<Letter>();
        for (var letter : letters) {
            int month = letter.month, day = letter.day;
            if (month == 2 && day == 29 && !today.isLeapYear()) day = 28;
            if (month == today.getMonthValue() && day == today.getDayOfMonth()) result.add(letter);
        }
        return result;
    }

    static Mail toMail(Letter letter) {
        var items = new ArrayList<MailItem>();
        for (var gift : letter.items) items.add(new MailItem(gift.itemId, gift.count));
        var mail =
                new Mail(
                        new MailContent(letter.title, letter.content, letter.sender),
                        items,
                        Utils.getCurrentSeconds() + EXPIRY_SECONDS);
        mail.importance = 1;
        return mail;
    }

    static List<Letter> all() {
        if (letters == null) {
            synchronized (BirthdayLetters.class) {
                if (letters == null) letters = load();
            }
        }
        return letters;
    }

    private static List<Letter> load() {
        try {
            return DataLoader.loadList(FILE, Letter.class);
        } catch (Exception e) {
            Grasscutter.getLogger().warn("Could not load the birthday letters.", e);
            return List.of();
        }
    }
}
