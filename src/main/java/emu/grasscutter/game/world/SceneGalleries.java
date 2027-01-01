package emu.grasscutter.game.world;

import static emu.grasscutter.net.proto.GalleryStopReasonOuterClass.GalleryStopReason.*;

import com.google.protobuf.CodedOutputStream;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.GalleryData;
import emu.grasscutter.game.player.WidgetPetHelper;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GalleryStopReasonOuterClass.GalleryStopReason;
import emu.grasscutter.scripts.constants.EventType;
import emu.grasscutter.scripts.data.ScriptArgs;
import emu.grasscutter.server.packet.send.PacketAbilityChangeNotify;
import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;

/**
 * The galleries a scene's scripts run. A gallery is the client's side of a mini-game or a special
 * fight: its display, its rules for the player and what its gadgets show.
 */
@RequiredArgsConstructor
public final class SceneGalleries {
    private static final int STAGE_START = 2;

    record Gallery(int id, int owner, int start, int end) {
        byte[] info(int players) {
            return fields(3, owner, 4, STAGE_START, 8, end, 12, players, 14, start, 15, id);
        }

        byte[] started(int players) {
            return fields(1, start, 2, id, 8, owner, 10, players, 13, end);
        }
    }

    private final Scene scene;
    private final Map<Integer, Gallery> running = new ConcurrentHashMap<>();
    /** By gallery and player, what a script picked for them from the gallery's selectable groups. */
    private final Map<Integer, Map<Integer, Integer>> picked = new ConcurrentHashMap<>();

    public boolean isRunning(int id) {
        return running.containsKey(id);
    }

    /** What a character, or the team, has while the running galleries last. */
    public List<String> abilities(int uid, boolean team) {
        return running.keySet().stream()
                .map(GameData.getGalleryDataMap()::get)
                .flatMap(g -> groups(g, picked.getOrDefault(g.getId(), Map.of()).get(uid), team))
                .flatMap(SceneGalleries::abilitiesOf)
                .toList();
    }

    static Stream<String> groups(GalleryData data, Integer pick, boolean team) {
        var always = team ? data.getTeamAbilityGroupList() : data.getAbilityGroupList();
        var choice = team ? data.getSelectableTeamAbilityGroupList() : data.getSelectableAbilityGroups();
        if (pick == null || pick < 0 || pick >= choice.size()) return always.stream();
        return Stream.concat(always.stream(), Stream.of(choice.get(pick)));
    }

    /** Gives the players one of the gallery's selectable groups in place of the last one. */
    public boolean pick(int id, Collection<Integer> uids, int index) {
        var data = GameData.getGalleryDataMap().get(id);
        if (data == null || !running.containsKey(id)) return false;

        var picks = picked.computeIfAbsent(id, key -> new ConcurrentHashMap<>());
        uids.forEach(uid -> picks.put(uid, index));
        sendAbilities(data);
        return true;
    }

    /** The lists name groups and single abilities alike. */
    private static Stream<String> abilitiesOf(String name) {
        var group = WidgetPetHelper.abilitiesOf(name);
        if (!group.isEmpty()) return group.stream();
        return GameData.getAbilityData(name) == null ? Stream.empty() : Stream.of(name);
    }

    private void sendAbilities(GalleryData data) {
        if (!data.getTeamAbilityGroupList().isEmpty()
                || !data.getSelectableTeamAbilityGroupList().isEmpty())
            for (var player : scene.getPlayers()) {
                var team = player.getTeamManager();
                if (team.getEntity() != null)
                    player.sendPacket(
                            new PacketAbilityChangeNotify(
                                    team.getEntity().getId(), team.getAbilityControlBlock()));
            }
        if (!data.getAbilityGroupList().isEmpty() || !data.getSelectableAbilityGroups().isEmpty())
            for (var player : scene.getPlayers())
                for (var avatar : player.getTeamManager().getActiveTeam())
                    player.sendPacket(new PacketAbilityChangeNotify(avatar));
    }

    /** False when it runs already or the game has no such gallery. */
    public boolean start(int id) {
        var data = GameData.getGalleryDataMap().get(id);
        if (data == null) return false;

        int now = scene.getSceneTimeSeconds();
        int end = data.getDuration() > 0 ? now + data.getDuration() : 0;
        var gallery = new Gallery(id, scene.getWorld().getHost().getUid(), now, end);
        if (running.putIfAbsent(id, gallery) != null) return false;

        int players = scene.getPlayerCount();
        send(PacketOpcodes._GalleryInitNotify, fields(9, id));
        send(PacketOpcodes.GalleryStartNotify, gallery.started(players));
        send(PacketOpcodes.SceneGalleryInfoNotify, nested(12, List.of(gallery.info(players))));
        sendAbilities(data);
        event(EventType.EVENT_GALLERY_START, id, 0, 0);
        return true;
    }

    /** What a script asks for. */
    public boolean stop(int id, boolean failed) {
        return stop(
                id,
                failed
                        ? GalleryStopReason_GALLERY_STOP_LUA_INTERRUPT_FAIL
                        : GalleryStopReason_GALLERY_STOP_LUA_INTERRUPT_SUCCESS);
    }

    /** What a player asks for. */
    public boolean interrupt(int id) {
        var data = GameData.getGalleryDataMap().get(id);
        return data != null
                && data.isCanInterruptByClient()
                && stop(id, GalleryStopReason_GALLERY_STOP_CLIENT_INTERRUPT);
    }

    public void onTick() {
        int now = scene.getSceneTimeSeconds();
        for (var gallery : running.values()) {
            if (gallery.end() > 0 && now >= gallery.end())
                stop(gallery.id(), GalleryStopReason_GALLERY_STOP_TIMEUP);
        }
    }

    private boolean stop(int id, GalleryStopReason reason) {
        if (running.remove(id) == null) return false;
        picked.remove(id);

        send(PacketOpcodes.GalleryStopNotify, fields(3, reason.getNumber(), 8, id));
        sendAbilities(GameData.getGalleryDataMap().get(id));
        boolean won = reason == GalleryStopReason_GALLERY_STOP_LUA_INTERRUPT_SUCCESS;
        event(EventType.EVENT_GALLERY_STOP, id, won ? 0 : 1, reason.getNumber());
        return true;
    }

    /** For a client that has just entered the scene. */
    public BasePacket list() {
        int players = scene.getPlayerCount();
        return packet(
                PacketOpcodes.GetAllSceneGalleryInfoRsp,
                nested(8, running.values().stream().map(g -> g.info(players)).toList()));
    }

    private void event(int type, int id, int param2, int param3) {
        scene
                .getScriptManager()
                .callEvent(new ScriptArgs(0, type, id, param2).setParam3(param3));
    }

    private void send(int opcode, byte[] data) {
        scene.broadcastPacket(packet(opcode, data));
    }

    private static BasePacket packet(int opcode, byte[] data) {
        var packet = new BasePacket(opcode);
        packet.setData(data);
        return packet;
    }

    /** The messages have no names in the 7.3 client, so the numbers are written here directly. */
    static byte[] fields(int... pairs) {
        return write(
                out -> {
                    for (int i = 0; i < pairs.length; i += 2)
                        if (pairs[i + 1] != 0) out.writeUInt32(pairs[i], pairs[i + 1]);
                });
    }

    private static byte[] nested(int field, List<byte[]> messages) {
        return write(
                out -> {
                    for (var message : messages) out.writeByteArray(field, message);
                });
    }

    private interface Writer {
        void write(CodedOutputStream out) throws IOException;
    }

    private static byte[] write(Writer writer) {
        try {
            var bytes = new ByteArrayOutputStream();
            var out = CodedOutputStream.newInstance(bytes);
            writer.write(out);
            out.flush();
            return bytes.toByteArray();
        } catch (IOException impossible) {
            throw new UncheckedIOException(impossible);
        }
    }
}
