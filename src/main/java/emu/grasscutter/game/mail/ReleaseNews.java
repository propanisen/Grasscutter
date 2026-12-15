package emu.grasscutter.game.mail;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.utils.FileUtils;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Sends each player one mail per release with what changed in it.
 *
 * <p>The in-game announcements board does not load with 7.2 clients, so the release notes go to the
 * mailbox instead. They come from CHANGELOG.md, which the build copies into the jar: the newest
 * section with a release tag ({@code ## v7.2.0-N (date)}) becomes the mail. Changes still under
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

    private static final Pattern RELEASE_HEADING = Pattern.compile("^## (v\\S+)(.*)$");
    private static final Pattern LINK = Pattern.compile("\\[([^]]+)]\\([^)]+\\)");

    private static volatile Release latest;
    private static volatile boolean loaded;

    private ReleaseNews() {}

    /** A release section of the changelog. */
    record Release(String tag, String notes) {}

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
                toMailText(release.notes())
                        + "\n\n<type=\"browser\" text=\"Full notes on GitHub\" href=\""
                        + REPOSITORY
                        + "/releases/tag/"
                        + release.tag()
                        + "\"/>";
        mail.expireTime = Instant.now().getEpochSecond() + EXPIRY_SECONDS;
        mail.importance = 1;
        return mail;
    }

    static Release latest() {
        if (!loaded) {
            synchronized (ReleaseNews.class) {
                if (!loaded) {
                    latest = readBundled();
                    loaded = true;
                }
            }
        }
        return latest;
    }

    private static Release readBundled() {
        try {
            var bytes = FileUtils.readResource(RESOURCE);
            if (bytes == null || bytes.length == 0) return null;
            return newestRelease(new String(bytes, StandardCharsets.UTF_8));
        } catch (Exception e) {
            Grasscutter.getLogger().warn("Could not read the bundled release notes.", e);
            return null;
        }
    }

    /** The first section headed by a release tag; "Unreleased" and the intro are skipped. */
    static Release newestRelease(String changelog) {
        String tag = null;
        var notes = new StringBuilder();
        for (var line : changelog.split("\\R", -1)) {
            if (line.startsWith("## ")) {
                if (tag != null) break;
                var heading = RELEASE_HEADING.matcher(line);
                if (heading.matches()) tag = heading.group(1);
                continue;
            }
            if (tag != null) notes.append(line).append('\n');
        }
        return tag == null ? null : new Release(tag, notes.toString().strip());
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

    private static String plain(String text) {
        return LINK.matcher(text).replaceAll("$1").replace("**", "").replace("`", "");
    }
}
