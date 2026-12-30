package emu.grasscutter.game.beyond;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.player.ProfilePictureHelper;
import emu.grasscutter.net.proto.BeyondPlayerInfo._BeyondPlayerInfo;
import emu.grasscutter.net.proto.BeyondPlayerSocialInfo._BeyondPlayerSocialInfo;
import emu.grasscutter.net.proto.BeyondProfilePicture._BeyondProfilePicture;
import emu.grasscutter.net.proto.BydPlayerDetailOnlineInfo._BydPlayerDetailOnlineInfo;
import emu.grasscutter.net.proto.DEDHCCHNKEOOuterClass.DEDHCCHNKEO;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.send.PacketBeyondHallDataNotify;

/** Projections of saved player data for the separate Beyond profile queries. */
public final class BeyondPlayerProfiles {
    /** The Wonderland level grows by playing Wonderlands, which is not possible here. */
    public static final int LEVEL = 1;

    /** The highest one: with a lower one the editor has fewer places for levels and locked functions. */
    public static final int CREATOR_LEVEL = 5;

    private BeyondPlayerProfiles() {}

    public static Player resolve(GameSession session, int uid) {
        if (uid == session.getPlayer().getUid()) return session.getPlayer();
        return session.getServer() == null ? null : session.getServer().getPlayerByUid(uid, true);
    }

    public static _BeyondPlayerSocialInfo social(Player player) {
        return _BeyondPlayerSocialInfo.newBuilder()
                .setUid(player.getUid())
                .setBeyondPlayerLevel(LEVEL)
                .setCreatorLevel(CREATOR_LEVEL)
                .setNickname(player.getNickname() == null ? "" : player.getNickname())
                .setSignature(player.getSignature() == null ? "" : player.getSignature())
                .setNameCardId(player.getNameCardId())
                .setBeyondProfilePicture(picture(player))
                .setProfilePicture(
                        ProfilePictureHelper.toProto(player.getHeadImage()).toBuilder()
                                .setProfileFrameId(player.getProfileFrameId()))
                .build();
    }

    /**
     * The server's chat accounts (uid 99 and 97) have no saved player. The client asks for its Wonderland
     * profile at login (from the server chat) and, with only an "invalid uid" answer, threw
     * ArgumentOutOfRangeException in its own log; it gets a plain profile instead.
     */
    public static _BeyondPlayerSocialInfo serverAccount(int uid) {
        var info = emu.grasscutter.config.Configuration.GAME_INFO;
        var account =
                uid == emu.grasscutter.GameConstants.SERVER_DPS_UID
                        ? info.dpsAccount
                        : info.serverAccount;
        int avatarId = account != null ? account.avatarId : 10000007;
        var builder =
                _BeyondPlayerSocialInfo.newBuilder()
                        .setUid(uid)
                        .setNickname(account != null && account.nickName != null ? account.nickName : "Server")
                        .setSignature(account != null && account.signature != null ? account.signature : "")
                        .setNameCardId(account != null ? account.nameCardId : 210001)
                        .setProfilePicture(ProfilePictureHelper.toProto(avatarId));
        builder.setBeyondProfilePicture(
                _BeyondProfilePicture.newBuilder().setProfilePictureId(defaultPicture(10000118)));
        return builder.build();
    }

    /** The portrait of the player's own figure, Manekin (10000117) or Manekina (10000118). */
    static int defaultPicture(int beyondAvatarId) {
        return beyondAvatarId == 10000118 ? 900002 : 900001;
    }

    public static _BeyondProfilePicture picture(Player player) {
        int id = player.getBeyondProfilePictureId();
        // 900003 is only the game's sign for a missing picture, 900004 a photo slot.
        if (id == 0 || id >= 900003) id = defaultPicture(player.getBeyondAvatarId());
        return _BeyondProfilePicture.newBuilder().setProfilePictureId(id).build();
    }

    public static _BeyondPlayerInfo presence(Player player) {
        boolean inHall =
                GameData.getBeyondHallDataMap().values().stream()
                        .anyMatch(hall -> hall.getMainSceneId() == player.getSceneId());
        var info = _BeyondPlayerInfo.newBuilder();
        // The game expects a detail for everybody who is online, an empty one in Teyvat.
        if (player.getSession() != null)
            info.setBydPlayerDetailOnlineInfo(_BydPlayerDetailOnlineInfo.getDefaultInstance());
        if (inHall)
            info.setBydPlayerDetailOnlineInfo(
                    _BydPlayerDetailOnlineInfo.newBuilder()
                            .setPlayerState(
                                    _BydPlayerDetailOnlineInfo.HHKELHAFBIE.HHKELHAFBIE_HALL)
                            .setHall(
                                    DEDHCCHNKEO.newBuilder()
                                            .setHallGuid(PacketBeyondHallDataNotify.hallGuid(player))));
        return info.setUid(player.getUid())
                .setOnlineState(
                        player.getSession() != null
                                ? _BeyondPlayerInfo.OLNNFFJAAPM.OLNNFFJAAPM_ONLINE
                                : _BeyondPlayerInfo.OLNNFFJAAPM.OLNNFFJAAPM_OFFLINE)
                .setWorldType(
                        inHall
                                ? _BeyondPlayerInfo.EMLLHGLCCJJ.EMLLHGLCCJJ_BEYOND
                                : _BeyondPlayerInfo.EMLLHGLCCJJ.EMLLHGLCCJJ_TEYVAT)
                .build();
    }

    /** The server's own contacts are in Teyvat and cannot be invited. */
    public static _BeyondPlayerInfo serverPresence(int uid) {
        return _BeyondPlayerInfo.newBuilder()
                .setUid(uid)
                .setOnlineState(_BeyondPlayerInfo.OLNNFFJAAPM.OLNNFFJAAPM_OFFLINE)
                .setWorldType(_BeyondPlayerInfo.EMLLHGLCCJJ.EMLLHGLCCJJ_TEYVAT)
                .build();
    }

    /** The other players on the server, at most ten. */
    public static java.util.List<Integer> otherPlayers(Player player) {
        return player.getServer().getPlayers().keySet().stream()
                .filter(uid -> uid != player.getUid())
                .limit(10)
                .toList();
    }
}
