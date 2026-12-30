package emu.grasscutter.game.player;

import static emu.grasscutter.config.Configuration.GAME_INFO;

import emu.grasscutter.BuildConfig;
import emu.grasscutter.game.mail.ReleaseNews;
import java.util.Objects;

/**
 * What a player is told once in the world: a chat message from the server when the server has been
 * rebuilt since the player was last in. A new player also gets the welcome banner, 30 seconds after
 * the first entry; later logins stay quiet.
 *
 * <p>The update notice used to be an AntiAddictNotify message box. The client draws that box with a
 * Chinese title and button, which the server cannot change, so it is a chat message now.
 *
 * <p>PostEnterSceneReq arrives after every scene entry; this runs at most once per login whichever
 * request gets here first.
 */
public final class EntryNotice {
    static final long BANNER_DELAY_MS = 30_000;
    static final String UPDATE_NOTICE =
            "The server has been updated and restarted since you were last online.";

    private EntryNotice() {}

    public static void sendOnce(Player player) {
        if (player == null || player.isEntryNoticeChecked()) return;
        player.setEntryNoticeChecked(true);

        boolean firstEntry = player.isPendingWelcomeNotice();
        if (firstEntry) {
            // The first world entry includes the 7.1 birth cinematic. A modal
            // AntiAddictNotify here interrupts the client-controlled intro.
            // Keep update notices on later logins.
            player.setPendingWelcomeNotice(false);
        } else if (!Objects.equals(player.getLastSeenBuildHash(), BuildConfig.GIT_HASH)) {
            var server = player.getServer();
            if (server != null && server.getChatSystem() != null) {
                server.getChatSystem().sendPrivateMessageFromServer(player.getUid(), UPDATE_NOTICE);
            }
        }

        player.setLastSeenBuildHash(BuildConfig.GIT_HASH);

        // One short mail per release; the full notes are on the announcements board.
        ReleaseNews.sendIfNew(player);
        emu.grasscutter.game.beyond.WonderlandGift.sendIfNew(player);

        // The welcome banner is for new players only: on every login it just gets in the way.
        if (!firstEntry) return;
        var server = player.getServer();
        if (server != null && server.getAnnouncementSystem() != null) {
            int ticks =
                    (int) Math.ceil(BANNER_DELAY_MS / (double) Math.max(1, GAME_INFO.tickRateMs));
            server.getScheduler()
                    .scheduleDelayedTask(
                            () -> {
                                if (player.isOnline())
                                    server.getAnnouncementSystem().sendActive(player);
                            },
                            Math.max(1, ticks));
        }
    }
}
