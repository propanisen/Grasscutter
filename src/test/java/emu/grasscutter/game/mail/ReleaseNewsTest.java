package emu.grasscutter.game.mail;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** Each release is mailed in short; the announcements board holds the full notes. */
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
        var release = ReleaseNews.parse(CHANGELOG).get(0);

        assertEquals("v7.2.0-3", release.tag());
        assertFalse(release.notes().contains("Not released yet"));
        assertFalse(release.notes().contains("Older"));
    }

    @Test
    void notesBecomePlainMailText() {
        var text = ReleaseNews.toMailText(ReleaseNews.parse(CHANGELOG).get(0).notes());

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
        var mail = ReleaseNews.toMail(ReleaseNews.parse(CHANGELOG).get(0));

        assertEquals("What's new in Grasscutter v7.2.0-3", mail.mailContent.title);
        assertTrue(
                mail.mailContent.content.contains(
                        "href=\"https://github.com/propanisen/Grasscutter/releases/tag/v7.2.0-3\""));
        assertTrue(mail.expireTime > java.time.Instant.now().getEpochSecond() + 100L * 86400);
    }

    @Test
    void mailShowsOnlyTheHighlights() {
        var release =
                ReleaseNews.parse(
                                """
                                ## v7.3.0-12 (2026-12-25)

                                > [!IMPORTANT]
                                > For server owners.

                                ### Highlights
                                - Fishing works.

                                ### Added
                                - Fishing, in every detail.
                                """)
                        .get(0);
        var content = ReleaseNews.toMail(release).mailContent.content;

        assertTrue(content.startsWith("• Fishing works.\n\nAll changes: Paimon menu"), content);
        assertFalse(content.contains("every detail"));
        assertFalse(content.contains("server owners"));
    }

    @Test
    void keepsTheLastFiveReleasesWithTheirDates() {
        var changelog = new StringBuilder("# Changelog\n\n## Unreleased\n- Later.\n");
        for (int i = 9; i > 0; i--) changelog.append("## v1.0-" + i + " (2026-01-0" + i + ")\n- N" + i + "\n");
        var releases = ReleaseNews.parse(changelog.toString());

        assertEquals(5, releases.size());
        assertEquals(new ReleaseNews.Release("v1.0-9", "2026-01-09", "- N9"), releases.get(0));
        assertEquals(new ReleaseNews.Release("v1.0-5", "2026-01-05", "- N5"), releases.get(4));
    }

    @Test
    void emphasisBecomesPlainText() {
        assertEquals("One Quest: Part II, 2 * 3", ReleaseNews.plain("**One** *Quest: Part II*, 2 * 3"));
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
