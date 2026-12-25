package emu.grasscutter.server.http.handlers;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.game.mail.ReleaseNews.Release;
import java.util.List;
import org.junit.jupiter.api.Test;

class NewsPageHandlerTest {
    @Test
    void turnsReleaseNotesIntoAPage() {
        var page =
                render(
                        """
                        > [!IMPORTANT]
                        > For server owners.

                        ### Fixed
                        - **One** thing that is
                          wrapped <here>.
                        - Two
                        ### Added
                        A line.
                        """);
        assertTrue(page.contains("</summary><h2>Fixed</h2>"));
        assertTrue(
                page.contains(
                        "<ul><li>One thing that is wrapped &lt;here&gt;.</li><li>Two</li></ul>"));
        assertTrue(page.contains("<h2>Added</h2><p>A line.</p>"));
        assertFalse(page.contains("server owners"));
    }

    @Test
    void tellsTheGameThatThePageHasLoaded() {
        var page = render("- One");
        // Without this the game closes the page after twelve seconds with an error.
        assertTrue(page.contains("tell(\"remove_close\")"));
        assertTrue(page.contains("tell(\"close\")"));
    }

    @Test
    void opensOnlyTheNewestRelease() {
        var page =
                NewsPageHandler.render(
                        List.of(
                                new Release("v2", "2026-12-25", "- New\n  - Part"),
                                new Release("v1", "", "- Old")));
        assertTrue(page.contains("<details open><summary>v2 <small>2026-12-25</small></summary>"));
        assertTrue(page.contains("<li>New</li><li class=\"sub\">Part</li>"));
        assertTrue(page.contains("<details><summary>v1</summary><ul><li>Old</li></ul></details>"));
    }

    private static String render(String notes) {
        return NewsPageHandler.render(List.of(new Release("v1", "", notes)));
    }
}
