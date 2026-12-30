package emu.grasscutter.server.packet.send;

import emu.grasscutter.data.GameData;
import emu.grasscutter.game.beyond.PrivateHall;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.BeyondHallAuthMode._BeyondHallAuthMode;
import emu.grasscutter.net.proto.CBBNGLIKLPNOuterClass.CBBNGLIKLPN;
import emu.grasscutter.net.proto.CostumeInfo._CostumeInfo;
import emu.grasscutter.net.proto.HKBHMENCKLGOuterClass.HKBHMENCKLG;
import emu.grasscutter.net.proto.KPBMANOIGANOuterClass.KPBMANOIGAN;
import emu.grasscutter.net.proto.LFPJDBOHNNFOuterClass.LFPJDBOHNNF;
import emu.grasscutter.net.proto.LLIKHFLIDBEOuterClass.LLIKHFLIDBE;
import emu.grasscutter.net.proto.MKOMLABLNNIOuterClass.MKOMLABLNNI;
import emu.grasscutter.net.proto.OFIIMMEDOKJOuterClass.OFIIMMEDOKJ;
import emu.grasscutter.net.proto.PrimitiveAvatarInfo._PrimitiveAvatarInfo;

/** The hall the player is in, independently of its furniture archive notification. */
public final class PacketBeyondHallDataNotify extends BasePacket {
    private static final String PUBLIC_NAME = "千星奇域公共大厅";
    private static final int PUBLIC_PLACES = 20;
    public static final int PRIVATE_PLACES = 12;
    /** A hall does not close by itself here; the game counts down from this again and again. */
    private static final int SHOWN_SECONDS = 6 * 60 * 60;

    public PacketBeyondHallDataNotify(Player player) {
        super(PacketOpcodes.BeyondHallDataNotify);
        int owner = owner(player);
        long guid = hallGuid(player);
        var world = player.getWorld();
        var host = world != null && world.getHost() != null ? world.getHost() : player;
        var template =
                GameData.getBeyondHallDataMap().values().stream()
                        .filter(hall -> hall.getMainSceneId() == player.getSceneId())
                        .findFirst()
                        .orElse(null);
        var settings = host.getPrivateHall();
        boolean own =
                template != null
                        && !template.isPublic()
                        && settings != null
                        && settings.getTemplate() == template.getId();
        String name = own ? host.getNickname() : PUBLIC_NAME;
        var auth =
                CBBNGLIKLPN
                        .newBuilder()
                        .setAuthMode(
                                own
                                        ? settings.getAuthMode()
                                        : _BeyondHallAuthMode.Value.HallAuthModeFreedom);
        // Only the owner sees the password.
        if (own && host == player) auth.setHallPasscode(settings.getPasscode());
        var description = LLIKHFLIDBE.newBuilder();
        if (own) description.setIEPFOMHBIPL(settings.getDescription()).addAllTagList(settings.getTags());
        else description.setIEPFOMHBIPL(PUBLIC_NAME);
        // Without the music the window "Manage" of the owner stays unfinished.
        if (template != null)
            description.setBgmId(
                    own ? settings.getMusic() : PrivateHall.musicOf(template.getId()));
        var state =
                MKOMLABLNNI.newBuilder().setCEBKMJFLDHD(auth).setMHEHLOLFJMO(description);
        var members =
                player.getScene() == null
                        ? java.util.List.of(player)
                        : player.getScene().getPlayers();
        // Without the template the hall menu keeps its placeholder texts.
        if (template != null)
            state.setHPCIHIGCEBE(template.getId())
                    .setHOPHJKLOKJG(template.isPublic() ? PUBLIC_PLACES : PRIVATE_PLACES);
        // GHBEOLFFDIP stays empty: it is for members who are away playing or editing a Wonderland, and
        // the game puts a stand-in figure into the hall for each of them.
        for (var member : members) {
            if (member.getSceneId() != player.getSceneId()) continue;
            state.addPlayerUidList(member.getUid());
        }
        state.setOMAEBMMIJPP(state.getPlayerUidListCount());
        var info =
                HKBHMENCKLG
                        .newBuilder()
                        .setHallGuid(guid)
                        .setMHEHLOLFJMO(OFIIMMEDOKJ.newBuilder().setPANIBIBDGAI(name))
                        .setIDBNNGJHNGL(KPBMANOIGAN.newBuilder().setDMPKBFGCNAJ(state));
        // Only a private hall has an owner and closes after a while.
        if (own)
            info.setBHHLAKCIKDG(settings.getCreateTime())
                    .setFGFNCOIHNOL(owner)
                    .setJIIHMAONKDJ(endTime());
        setData(LFPJDBOHNNF.newBuilder().setCNLCIBODPKN(info));
    }

    public static int endTime() {
        return (int) (System.currentTimeMillis() / 1000) + SHOWN_SECONDS;
    }

    private static int owner(Player player) {
        var world = player.getWorld();
        return world != null && world.getHost() != null
                ? world.getHost().getUid()
                : player.getUid();
    }

    /**
     * A stable identity for this host world's real hall scene, without claiming a saved archive.
     */
    public static long hallGuid(Player player) {
        return ((long) owner(player) << 32) | Integer.toUnsignedLong(player.getSceneId());
    }
}
