package emu.grasscutter.game.activity.leylinechallenge;

import com.google.protobuf.CodedInputStream;
import com.google.protobuf.CodedOutputStream;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.JJKBEPPIFIEOuterClass.JJKBEPPIFIE;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Native 7.2.0 wire encoding/decoding verified against go_proto/7.2.0/deobf-7.2.0.proto. */
public final class StygianProtocol {
    private StygianProtocol() {}

    public static Map<Integer, Integer> fields(byte[] payload) throws IOException {
        var result = new HashMap<Integer, Integer>();
        var in = CodedInputStream.newInstance(payload);
        for (int tag; (tag = in.readTag()) != 0; ) {
            if ((tag & 7) == 0) result.put(tag >>> 3, in.readUInt32());
            else if (!in.skipField(tag)) throw new IOException("Unexpected end group");
        }
        return result;
    }

    public static BasePacket packet(int opcode, int... pairs) {
        if (pairs.length % 2 != 0) throw new IllegalArgumentException();
        try {
            var bytes = new ByteArrayOutputStream();
            var out = CodedOutputStream.newInstance(bytes);
            for (int i = 0; i < pairs.length; i += 2) {
                if (pairs[i + 1] != 0) out.writeUInt32(pairs[i], pairs[i + 1]);
            }
            out.flush();
            var packet = new BasePacket(opcode);
            packet.setData(bytes.toByteArray());
            return packet;
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    /**
     * Parses a single CGIFNLOOHCA team message: repeated _ActivityAvatarInfo avatar_list = 6;
     * _ActivityAvatarInfo { bool is_trial_avatar = 5; uint32 avatar_id = 10; }
     */
    public static List<Integer> parseTeam(byte[] teamBytes) throws IOException {
        var avatars = new ArrayList<Integer>();
        var team = CodedInputStream.newInstance(teamBytes);
        for (int t; (t = team.readTag()) != 0; ) {
            if (t != 50) { // field 6, wire type 2
                team.skipField(t);
                continue;
            }
            var avatar = CodedInputStream.newInstance(team.readByteArray());
            int id = 0;
            boolean trial = false;
            for (int a; (a = avatar.readTag()) != 0; ) {
                if (a == 80) id = avatar.readUInt32(); // field 10
                else if (a == 40) trial = avatar.readBool(); // field 5
                else avatar.skipField(a);
            }
            if (trial || id <= 0 || avatars.size() >= 4) {
                throw new IOException("Invalid avatar selection");
            }
            avatars.add(id);
        }
        if (new HashSet<>(avatars).size() != avatars.size()) {
            throw new IOException("Duplicate avatar in team");
        }
        return List.copyOf(avatars);
    }

    /** Parses repeated CGIFNLOOHCA teams (up to 3 slots; empty slots permitted during editing). */
    public static List<List<Integer>> parseTeamList(byte[] payload, int fieldNumber)
            throws IOException {
        var teams = new ArrayList<List<Integer>>();
        int expectedTag = (fieldNumber << 3) | 2;
        var in = CodedInputStream.newInstance(payload);
        for (int tag; (tag = in.readTag()) != 0; ) {
            if (tag == expectedTag) {
                if (teams.size() >= 3) throw new IOException("Too many teams");
                teams.add(parseTeam(in.readByteArray()));
            } else {
                in.skipField(tag);
            }
        }
        return List.copyOf(teams);
    }

    // ---- 7.2.0 LeyLineChallenge responses ----

    /** HBABDAKOPED (26534): int32 retcode = 8. */
    public static BasePacket enterRsp(int retcode) {
        return packet(PacketOpcodes.LeyLineChallengeEnterRsp, 8, retcode);
    }

    /** GNJFJBMEPFH (1139): int32 retcode = 6. */
    public static BasePacket setTeamRsp(int retcode) {
        return packet(PacketOpcodes.LeyLineChallengeSetTeamRsp, 6, retcode);
    }

    /** CHMAEBPJPEI (25464): int32 retcode = 10. */
    public static BasePacket setRoundTeamRsp(int retcode) {
        return packet(PacketOpcodes.LeyLineChallengeSetRoundTeamRsp, 10, retcode);
    }

    /** NIMHKICMKLI (3376): int32 retcode = 4. */
    public static BasePacket startRsp(int retcode) {
        return packet(PacketOpcodes.LeyLineChallengeStartRsp, 4, retcode);
    }

    /** ILEKNHDFPDB (29973): int32 retcode = 4. */
    public static BasePacket retryRsp(int retcode) {
        return packet(PacketOpcodes.LeyLineChallengeRetryRsp, 4, retcode);
    }

    /** ELOEHJBGENJ (26896): int32 retcode = 11. */
    public static BasePacket terminateRsp(int retcode) {
        return packet(PacketOpcodes.LeyLineChallengeTerminateRsp, 11, retcode);
    }

    /** JEPLODEKHCN (21538): int32 retcode = 7; CFFHABAFOEO IAPPAFDCDAD = 9. */
    public static BasePacket getDataRsp(int retcode, JJKBEPPIFIE data) {
        try {
            var bytes = new ByteArrayOutputStream();
            var out = CodedOutputStream.newInstance(bytes);
            if (retcode != 0) out.writeInt32(7, retcode);
            if (data != null) out.writeByteArray(9, data.toByteArray());
            out.flush();
            var packet = new BasePacket(PacketOpcodes.LeyLineChallengeGetDataRsp);
            packet.setData(bytes.toByteArray());
            return packet;
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    // ---- 7.3 matchmaking responses & notifications (field numbers from the named 7.3 dump) ----

    /** PlayerStartMatchRsp: match_type = 9, dungeon_id = 12, retcode = 15. */
    public static BasePacket startMatch(int type, int dungeon, int code) {
        return packet(PacketOpcodes.PlayerStartMatchRsp, 15, code, 9, type, 12, dungeon);
    }

    /**
     * PlayerMatchInfoNotify: dungeon_id = 4, estimate_match_cost_time = 6, match_type = 7,
     * match_begin_time = 11, host_uid = 13.
     */
    public static BasePacket matchInfo(int dungeon, int host, int now) {
        return packet(
                PacketOpcodes.PlayerMatchInfoNotify, 7, 1, 6, 60, 11, now, 13, host, 4, dungeon);
    }

    /** PlayerMatchSuccNotify: dungeon_id = 6, host_uid = 7, match_type = 13, confirm_end_time = 15. */
    public static BasePacket matchSuccess(int dungeon, int host, int end) {
        return packet(PacketOpcodes.PlayerMatchSuccNotify, 6, dungeon, 13, 1, 15, end, 7, host);
    }

    /** PlayerMatchStopNotify: reason = 7, host_uid = 11, match_type = 15. */
    public static BasePacket matchStop(int host, int reason) {
        return packet(PacketOpcodes.PlayerMatchStopNotify, 11, host, 7, reason, 15, 1);
    }

    /** PlayerCancelMatchRsp: match_type = 4, retcode = 6. */
    public static BasePacket cancelMatch(int type, int code) {
        return packet(PacketOpcodes.PlayerCancelMatchRsp, 6, code, 4, type);
    }

    /**
     * PlayerConfirmMatchRsp: match_type = 2, retcode = 3, is_agreed = 7. The guest variant has no
     * name in the 7.3 dump; it keeps its 7.2 numbers (is_agreed = 4, retcode = 6, match_type = 13).
     */
    public static BasePacket confirmMatch(int type, boolean agree, boolean guest, int code) {
        return guest
                ? packet(
                        PacketOpcodes.PlayerGuestConfirmMatchRsp,
                        4,
                        agree ? 1 : 0,
                        6,
                        code,
                        13,
                        type)
                : packet(PacketOpcodes.PlayerConfirmMatchRsp, 2, type, 3, code, 7, agree ? 1 : 0);
    }

    /** PlayerMatchAgreedResultNotify: target_uid = 10, reason = 11, match_type = 13. */
    public static BasePacket matchAgreedResult(int targetUid, int matchType, int reason) {
        return packet(
                PacketOpcodes.PlayerMatchAgreedResultNotify,
                10,
                targetUid,
                13,
                matchType,
                11,
                reason);
    }
}
