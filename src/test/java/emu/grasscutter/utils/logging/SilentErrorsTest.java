package emu.grasscutter.utils.logging;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

final class SilentErrorsTest {
    @BeforeEach
    void clear() {
        SilentErrors.clear();
    }

    private static void failHere(int n) {
        SilentErrors.note(new IllegalStateException("broken " + n));
    }

    @Test
    void countsPerPlaceAndKeepsTheLastError() {
        failHere(1);
        failHere(2);
        SilentErrors.note(new NullPointerException());

        var places =
                SilentErrors.places().stream()
                        .filter(p -> p.where().startsWith("SilentErrorsTest:"))
                        .toList();
        assertEquals(2, places.size());
        assertEquals(2, places.get(0).count());
        assertEquals("IllegalStateException: broken 2", places.get(0).lastError());
        assertEquals("NullPointerException", places.get(1).lastError());
    }

    @Test
    void neverThrowsIntoTheCaller() {
        assertDoesNotThrow(() -> SilentErrors.note(null));
        assertDoesNotThrow(
                () ->
                        SilentErrors.note(
                                new RuntimeException() {
                                    @Override
                                    public String getMessage() {
                                        throw new IllegalStateException("no message");
                                    }
                                }));
    }

    /** A new catch-all block that hides an error has to report it. */
    @Test
    void everyIgnoredCatchAllReports() throws Exception {
        var silent = Pattern.compile("catch \\((?:Throwable|Exception) (ignored\\d?)\\) \\{([^}]*)");
        var missing = new ArrayList<String>();
        try (var files = Files.walk(Path.of("src/main/java"))) {
            for (var file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                var blocks = silent.matcher(Files.readString(file));
                while (blocks.find()) {
                    if (!Pattern.compile("\\b" + blocks.group(1) + "\\b")
                            .matcher(blocks.group(2))
                            .find()) missing.add(file + ": " + blocks.group());
                }
            }
        }
        assertTrue(missing.isEmpty(), "Call SilentErrors.note(...) in: " + missing);
    }
}
