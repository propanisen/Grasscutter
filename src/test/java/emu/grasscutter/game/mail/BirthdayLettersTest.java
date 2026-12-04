package emu.grasscutter.game.mail;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.mail.BirthdayLetters.Letter;
import emu.grasscutter.utils.JsonUtils;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class BirthdayLettersTest {
    private static Letter letter(int month, int day) {
        var letter = new Letter();
        letter.month = month;
        letter.day = day;
        return letter;
    }

    @Test
    void lettersOfTodayOnly() {
        var letters = List.of(letter(3, 14), letter(3, 14), letter(3, 15));

        assertEquals(2, BirthdayLetters.lettersFor(letters, LocalDate.of(2027, 3, 14)).size());
        assertEquals(0, BirthdayLetters.lettersFor(letters, LocalDate.of(2027, 4, 14)).size());
    }

    @Test
    void leapDayBirthdaysComeOnThe28thInOtherYears() {
        var letters = List.of(letter(2, 29));

        assertEquals(1, BirthdayLetters.lettersFor(letters, LocalDate.of(2027, 2, 28)).size());
        assertEquals(0, BirthdayLetters.lettersFor(letters, LocalDate.of(2028, 2, 28)).size());
        assertEquals(1, BirthdayLetters.lettersFor(letters, LocalDate.of(2028, 2, 29)).size());
    }

    @Test
    void bundledLettersAreComplete() throws Exception {
        var stream =
                BirthdayLetters.class.getResourceAsStream("/defaults/data/" + BirthdayLetters.FILE);
        assertNotNull(stream);
        List<Letter> letters;
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            letters = JsonUtils.loadToList(reader, Letter.class);
        }

        assertTrue(letters.size() > 100, "letters: " + letters.size());
        for (var letter : letters) {
            assertTrue(letter.month >= 1 && letter.month <= 12, letter.title);
            assertTrue(letter.day >= 1 && letter.day <= 31, letter.title);
            assertFalse(letter.title.isBlank());
            assertFalse(letter.content.isBlank(), letter.title);
            assertFalse(letter.items.isEmpty(), letter.title);
        }
        var mail = BirthdayLetters.toMail(letters.get(0));
        assertEquals(letters.get(0).sender, mail.mailContent.sender);
        assertEquals(letters.get(0).items.size(), mail.itemList.size());
    }
}
