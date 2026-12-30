package emu.grasscutter.game.beyond.graph;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.utils.*;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;

/** The kinds of nodes the editor knows, from the resource pack. */
final class GraphNodeTable {
    /**
     * One kind of node. The editor has a number of its own for every type of value a node can work
     * with; they all do the same.
     */
    record Kind(String name, List<Integer> ids) {}

    private static volatile Map<Integer, Kind> kinds;

    private GraphNodeTable() {}

    static Optional<Kind> find(int id) {
        return Optional.ofNullable(all().get(id));
    }

    static Map<Integer, Kind> all() {
        var loaded = kinds;
        if (loaded != null) return loaded;
        loaded = new HashMap<>();
        var file = FileUtils.getResourcePath("Server/wonderland_nodes.json");
        try {
            if (Files.isRegularFile(file))
                for (var kind : JsonUtils.loadToList(file, Kind.class))
                    for (int id : kind.ids()) loaded.put(id, kind);
            else
                Grasscutter.getLogger()
                        .warn("No {}: the logic of Wonderlands does not run", file.getFileName());
        } catch (IOException | RuntimeException e) {
            Grasscutter.getLogger().warn("Cannot read the nodes for Wonderlands", e);
        }
        kinds = loaded;
        return loaded;
    }

    static void use(Map<Integer, Kind> replacement) {
        kinds = replacement;
    }
}
