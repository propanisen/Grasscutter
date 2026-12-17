package emu.grasscutter.game.mail;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** The announcements board does not load in 7.2, so release notes are mailed instead. */
class ReleaseNewsTest {
    private static final String CHANGELOG =
            """
            # Changelog

            Intro text.

            ## Unreleased

            ### Fixed

            - Not released yet.

            ## v7.2.0-3 (2026-12-03)

            ### Fixed

            - **After dying, pressing OK did nothing** and the player stayed at 0 HP. See
              [the docs](https://example.org) and `PacketOpcodes`.

            ### Changed

            - The banner says Grasscutter.

            ## v7.2.0-2 (2026-12-03)

            - Older.
            """;

    @Test
    void newestReleaseSkipsUnreleasedAndStopsAtTheNextRelease() {
        var release = ReleaseNews.newestRelease(CHANGELOG);

        assertEquals("v7.2.0-3", release.tag());
        assertFalse(release.notes().contains("Not released yet"));
        assertFalse(release.notes().contains("Older"));
    }

    @Test
    void notesBecomePlainMailText() {
        var text = ReleaseNews.toMailText(ReleaseNews.newestRelease(CHANGELOG).notes());

        assertEquals(
                """
                Fixed:
                • After dying, pressing OK did nothing and the player stayed at 0 HP. See the docs \
                and PacketOpcodes.

                Changed:
                • The banner says Grasscutter.\
                """,
                text);
    }

    @Test
    void mailLinksToTheReleaseAndStaysLong() {
        var mail = ReleaseNews.toMail(ReleaseNews.newestRelease(CHANGELOG));

        assertEquals("What's new in Grasscutter v7.2.0-3", mail.mailContent.title);
        assertTrue(
                mail.mailContent.content.contains(
                        "href=\"https://github.com/propanisen/Grasscutter/releases/tag/v7.2.0-3\""));
        assertTrue(mail.expireTime > java.time.Instant.now().getEpochSecond() + 100L * 86400);
    }

    @Test
    void longNotesAreCut() {
        var notes = "- " + "word ".repeat(1000);
        var text = ReleaseNews.toMailText(notes + "\n- second");

        assertTrue(text.length() <= ReleaseNews.MAX_LENGTH + 1);
        assertTrue(text.endsWith("…"));
    }

    @Test
    void theJarCarriesTheChangelog() {
        var release = ReleaseNews.latest();

        assertNotNull(release, "CHANGELOG.md is not on the classpath");
        assertTrue(release.tag().matches("v\\d+\\.\\d+\\.\\d+-.+"), release.tag());
    }
}
