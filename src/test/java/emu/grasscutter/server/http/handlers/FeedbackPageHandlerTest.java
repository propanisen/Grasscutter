package emu.grasscutter.server.http.handlers;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FeedbackPageHandlerTest {
    @Test
    void thePageNamesTheIssueTrackerAsPlainText() {
        assertTrue(FeedbackPageHandler.PAGE.contains("github.com/propanisen/Grasscutter/issues"));
        assertTrue(FeedbackPageHandler.PAGE.contains("Thank you for playing"));
        // The game's built-in browser has no pointer; the page must not depend on clicks.
        assertFalse(FeedbackPageHandler.PAGE.contains("<a "));
        assertFalse(FeedbackPageHandler.PAGE.contains("<form"));
    }
}
