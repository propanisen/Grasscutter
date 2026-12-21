package emu.grasscutter.game.dungeons;

import com.google.protobuf.MessageLite;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.entity.EntityAvatar;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.packet.PacketOpcodes;
import emu.grasscutter.net.proto.DungeonCandidateTeamAvatarOuterClass.DungeonCandidateTeamAvatar;
import emu.grasscutter.net.proto.DungeonCandidateTeamDismissNotifyOuterClass.DungeonCandidateTeamDismissNotify;
import emu.grasscutter.net.proto.DungeonCandidateTeamDismissReasonOuterClass.DungeonCandidateTeamDismissReason;
import emu.grasscutter.net.proto.DungeonCandidateTeamInfoNotifyOuterClass.DungeonCandidateTeamInfoNotify;
import emu.grasscutter.net.proto.DungeonCandidateTeamInviteNotifyOuterClass.DungeonCandidateTeamInviteNotify;
import emu.grasscutter.net.proto.DungeonCandidateTeamInviteRspOuterClass.DungeonCandidateTeamInviteRsp;
import emu.grasscutter.net.proto.DungeonCandidateTeamPlayerLeaveNotifyOuterClass.DungeonCandidateTeamPlayerLeaveNotify;
import emu.grasscutter.net.proto.DungeonCandidateTeamPlayerLeaveReasonOuterClass.DungeonCandidateTeamPlayerLeaveReason;
import emu.grasscutter.net.proto.DungeonCandidateTeamPlayerStateOuterClass.DungeonCandidateTeamPlayerState;
import emu.grasscutter.net.proto.DungeonCandidateTeamRefuseNotifyOuterClass.DungeonCandidateTeamRefuseNotify;
import emu.grasscutter.net.proto.DungeonCandidateTeamReplyInviteRspOuterClass.DungeonCandidateTeamReplyInviteRsp;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.game.GameServer;
import emu.grasscutter.server.packet.send.PacketPlayerEnterDungeonRsp;
import java.util.*;

/**
 * The co-op domain team ("candidate team"): players who are already in one world form a team at a
 * domain, invite the others, pick their characters, get ready, and enter the domain together.
 *
 * <p>The client's replies to create, ready, leave, kick and the character choice have no known
 * 7.3 CmdId (unnamed in the 7.3 dump); the team state reaches the clients through {@code
 * DungeonCandidateTeamInfoNotify}.
 */
public final class DungeonCandidateTeams {
    private static final Map<GameServer, DungeonCandidateTeams> INSTANCES = new HashMap<>();
    private static final int INVITE_SECONDS = 30;

    public static synchronized DungeonCandidateTeams of(GameServer server) {
        return INSTANCES.computeIfAbsent(server, DungeonCandidateTeams::new);
    }

    static final class Team {
        final int creator;
        final int dungeonId;
        final int pointId;
        /** Members in join order; the creator first. */
        final List<Integer> members = new ArrayList<>();
        final Set<Integer> invited = new HashSet<>();
        final Map<Integer, DungeonCandidateTeamPlayerState> states = new HashMap<>();
        final Map<Integer, List<Long>> chosenAvatars = new HashMap<>();
        /** The creator's enter request waits for the others to be ready. */
        boolean creatorEnterPending;

        Team(int creator, int dungeonId, int pointId) {
            this.creator = creator;
            this.dungeonId = dungeonId;
            this.pointId = pointId;
        }

        boolean allReady() {
            return !members.isEmpty()
                    && invited.isEmpty()
                    && members.stream()
                            .allMatch(
                                    u ->
                                            states.get(u)
                                                    == DungeonCandidateTeamPlayerState
                                                            .DungeonCandidateTeamPlayerState_READY);
        }
    }

    private final GameServer server;
    /** Player uid (member or invited) to their team. */
    private final Map<Integer, Team> byPlayer = new HashMap<>();

    private DungeonCandidateTeams(GameServer server) {
        this.server = server;
    }

    // ---- requests ----

    public synchronized void create(Player p, int dungeonId, int pointId) {
        leave(p, DungeonCandidateTeamPlayerLeaveReason.DungeonCandidateTeamPlayerLeaveReason_NORMAL);
        var team = new Team(p.getUid(), dungeonId, pointId);
        join(team, p);
        Grasscutter.getLogger()
                .info("Domain team created by {} for dungeon {}", p.getUid(), dungeonId);
        broadcastInfo(team);
    }

    public synchronized void invite(Player p, List<Integer> uids) {
        var team = memberTeam(p);
        var invalid = new ArrayList<Integer>();
        for (int uid : uids) {
            Player target = server.getPlayerByUid(uid);
            if (team == null
                    || target == null
                    || !target.isOnline()
                    || target.getWorld() != p.getWorld()
                    || team.members.contains(uid)
                    || byPlayer.containsKey(uid)) {
                invalid.add(uid);
                continue;
            }
            team.invited.add(uid);
            byPlayer.put(uid, team);
            send(
                    target,
                    PacketOpcodes.DungeonCandidateTeamInviteNotify,
                    DungeonCandidateTeamInviteNotify.newBuilder()
                            .setDungeonId(team.dungeonId)
                            .setPlayerUid(p.getUid())
                            .setValidDeadlineTimeSec(
                                    (int) (System.currentTimeMillis() / 1000) + INVITE_SECONDS)
                            .build());
        }
        send(
                p,
                PacketOpcodes.DungeonCandidateTeamInviteRsp,
                DungeonCandidateTeamInviteRsp.newBuilder()
                        .setRetcode(team == null ? Retcode.RET_FAIL_VALUE : 0)
                        .addAllInvalidPlayerUids(invalid)
                        .build());
    }

    public synchronized void reply(Player p, boolean accept) {
        var team = byPlayer.get(p.getUid());
        boolean invited = team != null && team.invited.remove(p.getUid());
        var rsp =
                DungeonCandidateTeamReplyInviteRsp.newBuilder()
                        .setRetcode(invited ? 0 : Retcode.RET_FAIL_VALUE)
                        .setDungeonId(team == null ? 0 : team.dungeonId);
        send(p, PacketOpcodes.DungeonCandidateTeamReplyInviteRsp, rsp.build());
        if (!invited) return;
        if (accept) {
            join(team, p);
            broadcastInfo(team);
        } else {
            byPlayer.remove(p.getUid());
            broadcast(
                    team,
                    PacketOpcodes.DungeonCandidateTeamRefuseNotify,
                    DungeonCandidateTeamRefuseNotify.newBuilder().setPlayerUid(p.getUid()).build());
            afterSomeoneGone(team);
        }
    }

    public synchronized void setChangingAvatar(Player p, boolean changing) {
        var team = memberTeam(p);
        if (team == null) return;
        team.states.put(
                p.getUid(),
                changing
                        ? DungeonCandidateTeamPlayerState.DungeonCandidateTeamPlayerState_CHANGING_AVATAR
                        : DungeonCandidateTeamPlayerState.DungeonCandidateTeamPlayerState_IDLE);
        broadcastInfo(team);
    }

    public synchronized void changeAvatar(Player p, List<Long> guids) {
        var team = memberTeam(p);
        if (team == null) return;
        team.chosenAvatars.put(p.getUid(), List.copyOf(guids));
        team.states.put(
                p.getUid(), DungeonCandidateTeamPlayerState.DungeonCandidateTeamPlayerState_IDLE);
        broadcastInfo(team);
    }

    public synchronized void setReady(Player p, boolean ready) {
        var team = memberTeam(p);
        if (team == null) return;
        team.states.put(
                p.getUid(),
                ready
                        ? DungeonCandidateTeamPlayerState.DungeonCandidateTeamPlayerState_READY
                        : DungeonCandidateTeamPlayerState.DungeonCandidateTeamPlayerState_IDLE);
        broadcastInfo(team);
        if (team.allReady()) start(team);
    }

    public synchronized void kick(Player p, int uid) {
        var team = memberTeam(p);
        if (team == null || team.creator != p.getUid() || uid == p.getUid()) return;
        Player target = server.getPlayerByUid(uid);
        if (target != null && team.members.contains(uid)) {
            leave(target, DungeonCandidateTeamPlayerLeaveReason.DungeonCandidateTeamPlayerLeaveReason_BE_KICK);
        }
    }

    /** Leaving the team, also on logout or when the player leaves the world. */
    public synchronized void leave(Player p, DungeonCandidateTeamPlayerLeaveReason reason) {
        var team = byPlayer.remove(p.getUid());
        if (team == null) return;
        if (team.invited.remove(p.getUid())) {
            afterSomeoneGone(team);
            return;
        }
        team.members.remove(Integer.valueOf(p.getUid()));
        team.states.remove(p.getUid());
        team.chosenAvatars.remove(p.getUid());
        var leaveNotify =
                DungeonCandidateTeamPlayerLeaveNotify.newBuilder()
                        .setPlayerUid(p.getUid())
                        .setReason(reason)
                        .build();
        send(p, PacketOpcodes.DungeonCandidateTeamPlayerLeaveNotify, leaveNotify);
        if (team.creator == p.getUid() || team.members.isEmpty()) {
            dismiss(
                    team,
                    reason
                                    == DungeonCandidateTeamPlayerLeaveReason
                                            .DungeonCandidateTeamPlayerLeaveReason_DISCONNECT
                            ? DungeonCandidateTeamDismissReason
                                    .DungeonCandidateTeamDismissReason_DISCONNECT
                            : DungeonCandidateTeamDismissReason.DungeonCandidateTeamDismissReason_NORMAL,
                    p.getUid());
            return;
        }
        broadcast(team, PacketOpcodes.DungeonCandidateTeamPlayerLeaveNotify, leaveNotify);
        broadcastInfo(team);
        afterSomeoneGone(team);
    }

    /**
     * A member left or an invitee refused while the creator may be waiting to enter. If nobody
     * else is left, the creator is not taken in alone: the held enter is refused and the creator
     * stays in the team, free to invite again or to press enter once more to go alone.
     */
    private void afterSomeoneGone(Team team) {
        if (team.creatorEnterPending && team.members.size() < 2 && team.invited.isEmpty()) {
            team.states.put(
                    team.creator,
                    DungeonCandidateTeamPlayerState.DungeonCandidateTeamPlayerState_IDLE);
            answerCreator(team, false);
            broadcastInfo(team);
        } else if (team.allReady()) {
            start(team);
        }
    }

    /**
     * The creator pressed enter (normal {@code PlayerEnterDungeonReq}; seen in game on 7.3 while
     * the others were still choosing characters). With other members or open invites the request
     * is held: the creator counts as ready, and everyone enters together once all are ready. The
     * creator's reply is sent then, or as a refusal when the team breaks up.
     *
     * @return true if the request is held or answered here
     */
    public synchronized boolean holdCreatorEnter(Player p, int pointId, int dungeonId) {
        var team = memberTeam(p);
        if (team == null || team.creator != p.getUid() || team.dungeonId != dungeonId) return false;
        // Hold while anyone else is in the team or still has an open invite: the creator may
        // only enter once everyone has answered and is ready (seen in game: enter pressed four
        // seconds before the friend accepted).
        if (team.members.size() < 2 && team.invited.isEmpty()) {
            clear(team);
            return false;
        }
        team.creatorEnterPending = true;
        team.states.put(
                p.getUid(), DungeonCandidateTeamPlayerState.DungeonCandidateTeamPlayerState_READY);
        broadcastInfo(team);
        if (team.allReady()) start(team);
        return true;
    }

    public synchronized boolean inTeam(int uid) {
        return byPlayer.containsKey(uid);
    }

    // ---- team life cycle ----

    private void join(Team team, Player p) {
        team.members.add(p.getUid());
        team.states.put(
                p.getUid(), DungeonCandidateTeamPlayerState.DungeonCandidateTeamPlayerState_IDLE);
        byPlayer.put(p.getUid(), team);
    }

    private void start(Team team) {
        var players = new ArrayList<Player>();
        for (int uid : team.members) {
            Player m = server.getPlayerByUid(uid);
            if (m == null || !m.isOnline()) {
                dismiss(team, DungeonCandidateTeamDismissReason.DungeonCandidateTeamDismissReason_DISCONNECT, uid);
                return;
            }
            players.add(m);
        }
        clear(team);
        var dungeons = server.getDungeonSystem();
        // The creator opens the domain; the others in the same world join that run.
        for (Player m : players) {
            if (!dungeons.enterDungeon(m, team.pointId, team.dungeonId, true)) {
                Grasscutter.getLogger()
                        .warn(
                                "Domain team entry failed for {} (dungeon {})",
                                m.getUid(),
                                team.dungeonId);
            }
        }
        Grasscutter.getLogger()
                .info("Domain team entered dungeon {}: {}", team.dungeonId, team.members);
        answerCreator(team, true);
    }

    private void answerCreator(Team team, boolean success) {
        if (!team.creatorEnterPending) return;
        team.creatorEnterPending = false;
        Player creator = server.getPlayerByUid(team.creator);
        if (creator != null && creator.isOnline()) {
            creator.sendPacket(new PacketPlayerEnterDungeonRsp(team.pointId, team.dungeonId, success));
        }
    }

    private void dismiss(Team team, DungeonCandidateTeamDismissReason reason, int uid) {
        var notify =
                DungeonCandidateTeamDismissNotify.newBuilder()
                        .setReason(reason)
                        .setPlayerUid(uid)
                        .build();
        broadcast(team, PacketOpcodes.DungeonCandidateTeamDismissNotify, notify);
        answerCreator(team, false);
        for (int invitee : team.invited) {
            Player p = server.getPlayerByUid(invitee);
            if (p != null) send(p, PacketOpcodes.DungeonCandidateTeamDismissNotify, notify);
        }
        clear(team);
    }

    private void clear(Team team) {
        byPlayer.values().removeIf(t -> t == team);
    }

    private Team memberTeam(Player p) {
        var team = byPlayer.get(p.getUid());
        return team != null && team.members.contains(p.getUid()) ? team : null;
    }

    // ---- packets ----

    DungeonCandidateTeamInfoNotify info(Team team) {
        var b = DungeonCandidateTeamInfoNotify.newBuilder().setDungeonId(team.dungeonId);
        for (int uid : team.members) {
            var state = team.states.get(uid);
            b.putPlayerStateMap(uid, state);
            if (state == DungeonCandidateTeamPlayerState.DungeonCandidateTeamPlayerState_READY) {
                b.addReadyPlayerUid(uid);
            }
            Player p = server.getPlayerByUid(uid);
            if (p == null) continue;
            for (var avatar : teamAvatars(p, team.chosenAvatars.get(uid))) {
                b.addAvatarList(
                        DungeonCandidateTeamAvatar.newBuilder()
                                .setPlayerUid(uid)
                                .setAvatarInfo(avatar.toProto()));
            }
        }
        return b.build();
    }

    private static List<emu.grasscutter.game.avatar.Avatar> teamAvatars(
            Player p, List<Long> chosen) {
        var out = new ArrayList<emu.grasscutter.game.avatar.Avatar>();
        if (chosen != null) {
            for (long guid : chosen) {
                var a = p.getAvatars().getAvatarByGuid(guid);
                if (a != null) out.add(a);
            }
            if (!out.isEmpty()) return out;
        }
        for (EntityAvatar e : p.getTeamManager().getActiveTeam()) out.add(e.getAvatar());
        return out;
    }

    private void broadcastInfo(Team team) {
        broadcast(team, PacketOpcodes.DungeonCandidateTeamInfoNotify, info(team));
    }

    private void broadcast(Team team, int opcode, MessageLite message) {
        for (int uid : team.members) {
            Player p = server.getPlayerByUid(uid);
            if (p != null && p.isOnline()) send(p, opcode, message);
        }
    }

    private static void send(Player p, int opcode, MessageLite message) {
        var packet = new BasePacket(opcode);
        packet.setData(message);
        p.sendPacket(packet);
    }
}
