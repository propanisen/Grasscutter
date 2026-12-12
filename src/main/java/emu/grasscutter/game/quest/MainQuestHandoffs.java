package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.utils.JsonUtils;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Main quests that follow another one, where the data lost the link.
 *
 * <p>A finished main quest starts the quests in its suggestTrackMainQuestList. Some lack that list
 * while the next quest starts with the "quest 0" placeholder, so nothing ever starts it. Each entry
 * in main_quest_handoffs.json names its public source.
 */
public final class MainQuestHandoffs {
    static final String RESOURCE = "/quests/main_quest_handoffs.json";

    static final class Handoff {
        int from;
        int to;
        String name;
        String source;
    }

    private static volatile Map<Integer, int[]> next;

    private MainQuestHandoffs() {}

    /** The main quests to start once this one is finished; empty if none. */
    public static int[] after(int mainQuestId) {
        var loaded = next;
        if (loaded == null) {
            loaded = index(read());
            next = loaded;
        }
        return loaded.getOrDefault(mainQuestId, new int[0]);
    }

    static List<Handoff> read() {
        try (var in = MainQuestHandoffs.class.getResourceAsStream(RESOURCE)) {
            if (in == null) return List.of();
            var list =
                    JsonUtils.loadToList(
                            new InputStreamReader(in, StandardCharsets.UTF_8), Handoff.class);
            return list == null ? List.of() : List.copyOf(list);
        } catch (IOException | RuntimeException e) {
            Grasscutter.getLogger().warn("Cannot read {}: {}", RESOURCE, e.toString());
            return List.of();
        }
    }

    static Map<Integer, int[]> index(List<Handoff> handoffs) {
        var map = new HashMap<Integer, List<Integer>>();
        for (var h : handoffs)
            if (h != null && h.from > 0 && h.to > 0)
                map.computeIfAbsent(h.from, k -> new ArrayList<>()).add(h.to);
        var out = new HashMap<Integer, int[]>();
        map.forEach((k, v) -> out.put(k, v.stream().mapToInt(Integer::intValue).toArray()));
        return out;
    }
}
