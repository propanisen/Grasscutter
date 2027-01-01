package emu.grasscutter.game.world;

import com.google.gson.*;
import emu.grasscutter.Grasscutter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * The map points each player has used up in their own world. Older versions kept one list for the
 * whole server; what is in it stays used up for everybody.
 */
final class ExploreClaims {
    private final Path file;
    private final Path[] sharedFiles;
    private final Map<Integer, Set<Integer>> byPlayer = new TreeMap<>();
    private final Set<Integer> shared = new HashSet<>();
    private boolean loaded;

    ExploreClaims(Path file, Path... sharedFiles) {
        this.file = file;
        this.sharedFiles = sharedFiles;
    }

    synchronized boolean contains(int uid, int point) {
        load();
        return shared.contains(point) || byPlayer.getOrDefault(uid, Set.of()).contains(point);
    }

    /** Everything that is used up in the world of this player. */
    synchronized Set<Integer> of(int uid) {
        load();
        var points = new HashSet<>(shared);
        points.addAll(byPlayer.getOrDefault(uid, Set.of()));
        return points;
    }

    /** False if the point was used up before. */
    synchronized boolean add(int uid, int point) {
        if (contains(uid, point)) return false;
        byPlayer.computeIfAbsent(uid, key -> new TreeSet<>()).add(point);
        save();
        return true;
    }

    private void load() {
        if (loaded) return;
        loaded = true;
        for (var old : sharedFiles) {
            for (var key : read(old).keySet()) shared.add(Integer.parseInt(key));
        }
        for (var entry : read(file).entrySet()) {
            var points = new TreeSet<Integer>();
            for (var point : entry.getValue().getAsJsonArray()) points.add(point.getAsInt());
            byPlayer.put(Integer.parseInt(entry.getKey()), points);
        }
    }

    private static JsonObject read(Path path) {
        if (!Files.isRegularFile(path)) return new JsonObject();
        try {
            return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8))
                    .getAsJsonObject();
        } catch (IOException | RuntimeException exception) {
            Grasscutter.getLogger().warn("Could not read {}.", path, exception);
            return new JsonObject();
        }
    }

    private void save() {
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Files.writeString(file, new Gson().toJson(byPlayer), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            Grasscutter.getLogger().warn("Could not write {}.", file, exception);
        }
    }
}
