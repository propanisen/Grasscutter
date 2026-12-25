package emu.grasscutter.game.mail;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.utils.FileUtils;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Sends each player one short mail per release and holds the notes for the news page.
 *
 * <p>The notes come from CHANGELOG.md, which the build copies into the jar. The mail shows the
 * "Highlights" of the newest section with a release tag ({@code ## v7.3.0-N (date)}); the full
 * notes of the last releases stand behind the announcements button. Changes still under
 * "Unreleased" wait for their release, so a player gets one mail per release and not one per
 * restart.
 */
public final class ReleaseNews {
    static final String RESOURCE = "/release/CHANGELOG.md";
    static final String REPOSITORY = "https://github.com/propanisen/Grasscutter";
    static final String SENDER = "Grasscutter";

    /** Mail text beyond this is cut at a line; the full notes are one link away. */
    static final int MAX_LENGTH = 3000;

    /** Release notes stay in the mailbox for half a year. */
    static final long EXPIRY_SECONDS = 180L * 24 * 60 * 60;

    /** Releases on the news page. */
    static final int KEPT_RELEASES = 5;

    private static final String HIGHLIGHTS = "### Highlights";
    private static final Pattern RELEASE_HEADING =
            Pattern.compile("^## (v\\S+)(?:\\s+\\(([^)]*)\\))?.*$");
    private static final Pattern ITALIC = Pattern.compile("\\*(\\S(?:[^*]*\\S)?)\\*");
    private static final Pattern LINK = Pattern.compile("\\[([^]]+)]\\([^)]+\\)");

    private static volatile List<Release> releases;

    private ReleaseNews() {}

    /** A release section of the changelog. */
    public record Release(String tag, String date, String notes) {}

    /** Mails the newest release notes to the player, unless they already got them. */
    public static void sendIfNew(Player player) {
        var release = latest();
        if (player == null || release == null) return;
        if (Objects.equals(player.getLastNewsRelease(), release.tag())) return;

        player.sendMail(toMail(release));
        player.setLastNewsRelease(release.tag());
    }

    static Mail toMail(Release release) {
        var mail = new Mail();
        mail.mailContent.title = "What's new in Grasscutter " + release.tag();
        mail.mailContent.sender = SENDER;
        mail.mailContent.content =
                toMailText(highlights(release.notes()))
                        + "\n\nAll changes: Paimon menu → Announcements."
                        + "\n\n<type=\"browser\" text=\"Full notes on GitHub\" href=\""
                        + REPOSITORY
                        + "/releases/tag/"
                        + release.tag()
                        + "\"/>";
        mail.expireTime = Instant.now().getEpochSecond() + EXPIRY_SECONDS;
        mail.importance = 1;
        return mail;
    }

    /** The newest release, or null without a changelog. */
    public static Release latest() {
        var all = releases();
        return all.isEmpty() ? null : all.get(0);
    }

    /** The last releases, newest first. */
    public static List<Release> releases() {
        if (releases == null) {
            synchronized (ReleaseNews.class) {
                if (releases == null) releases = readBundled();
            }
        }
        return releases;
    }

    private static List<Release> readBundled() {
        try {
            var bytes = FileUtils.readResource(RESOURCE);
            if (bytes == null || bytes.length == 0) return List.of();
            return parse(new String(bytes, StandardCharsets.UTF_8));
        } catch (Exception e) {
            Grasscutter.getLogger().warn("Could not read the bundled release notes.", e);
            return List.of();
        }
    }

    /** The first sections headed by a release tag; "Unreleased" and the intro are skipped. */
    static List<Release> parse(String changelog) {
        var found = new ArrayList<Release>();
        String tag = null;
        String date = "";
        var notes = new StringBuilder();
        for (var line : changelog.split("\\R", -1)) {
            if (!line.startsWith("## ")) {
                if (tag != null) notes.append(line).append('\n');
                continue;
            }
            if (tag != null) found.add(new Release(tag, date, notes.toString().strip()));
            if (found.size() == KEPT_RELEASES) return List.copyOf(found);
            notes.setLength(0);
            var heading = RELEASE_HEADING.matcher(line);
            tag = heading.matches() ? heading.group(1) : null;
            date = tag == null || heading.group(2) == null ? "" : heading.group(2);
        }
        if (tag != null) found.add(new Release(tag, date, notes.toString().strip()));
        return List.copyOf(found);
    }

    /** The "Highlights" list of a section; without one, all of its notes. */
    static String highlights(String notes) {
        int start = notes.indexOf(HIGHLIGHTS);
        if (start < 0) return notes;
        start += HIGHLIGHTS.length();
        int end = notes.indexOf("\n### ", start);
        return (end < 0 ? notes.substring(start) : notes.substring(start, end)).strip();
    }

    /**
     * Turns a changelog section into mail text: headings become labels, list items become bullets
     * with their wrapped lines joined, and Markdown emphasis, code marks and links become plain
     * text.
     */
    static String toMailText(String notes) {
        var lines = new ArrayList<String>();
        for (var raw : notes.split("\\R")) {
            var line = plain(raw.strip());
            if (raw.startsWith("### ")) {
                if (!lines.isEmpty()) lines.add("");
                lines.add(plain(raw.substring(4).strip()) + ":");
            } else if (raw.startsWith("- ")) {
                lines.add("• " + plain(raw.substring(2).strip()));
            } else if (!line.isEmpty() && raw.startsWith("  ") && !lines.isEmpty()) {
                lines.set(lines.size() - 1, lines.get(lines.size() - 1) + " " + line);
            } else if (!line.isEmpty()) {
                lines.add(line);
            }
        }

        var text = new StringBuilder();
        for (var line : lines) {
            if (text.length() + line.length() + 1 > MAX_LENGTH) {
                text.append("…");
                break;
            }
            if (!text.isEmpty()) text.append('\n');
            text.append(line);
        }
        return text.toString();
    }

    /** Without Markdown emphasis, code marks and links. */
    public static String plain(String text) {
        var unlinked = LINK.matcher(text).replaceAll("$1").replace("**", "").replace("`", "");
        return ITALIC.matcher(unlinked).replaceAll("$1");
    }
}
