package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.ResourceLoader;
import emu.grasscutter.scripts.SceneScriptIndex;
import emu.grasscutter.utils.JsonUtils;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Writes what {@link UnplayableQuests} decides for the loaded resources to {@code
 * build/unplayable-quests.json}: every main quest with its type and steps, the steps that are
 * skipped and why, the world quests that are not offered or kept, and every domain with whether it
 * can be entered, and the steps that end at their marker. The wiki list {@code Unplayable-quests} is made from this file.
 */
@Tag("integration")
@EnabledIfEnvironmentVariable(named = "GRASSCUTTER_UNPLAYABLE_EXPORT", matches = "1")
@ExtendWith(ServerResourceFixture.class)
class UnplayableQuestsExportTest {
    @Test
    void export() throws Exception {
        ResourceLoader.loadAll();
        var table = UnplayableQuests.get();
        var index = SceneScriptIndex.get();

        var mains = new ArrayList<Map<String, Object>>();
        var subsByMain = new TreeMap<Integer, List<Integer>>();
        GameData.getQuestDataMap()
                .values()
                .forEach(q ->
                        subsByMain
                                .computeIfAbsent(q.getMainId(), k -> new ArrayList<>())
                                .add(q.getSubId()));
        for (var entry : new TreeMap<>(GameData.getMainQuestDataMap()).entrySet()) {
            int id = entry.getKey();
            var main = entry.getValue();
            var subs = subsByMain.getOrDefault(id, List.of());
            var skipped = new TreeMap<Integer, String>();
            for (int sub : subs) {
                var reason = table.reason(sub);
                if (reason != null) skipped.put(sub, reason);
            }
            var out = new LinkedHashMap<String, Object>();
            out.put("id", id);
            out.put("type", UnplayableQuests.typeOf(main).name());
            out.put("titleHash", main.getTitleTextMapHash());
            out.put("series", main.getSeries());
            out.put("steps", subs.size());
            out.put("unplayable", skipped);
            out.put("blocked", table.isBlocked(id));
            out.put("keepReason", table.keepReason(id));
            mains.add(out);
        }

        var dungeons = new ArrayList<Map<String, Object>>();
        for (var dungeon : new TreeMap<>(GameData.getDungeonDataMap()).values()) {
            if (dungeon.getSceneId() <= 0) continue;
            var out = new LinkedHashMap<String, Object>();
            out.put("id", dungeon.getId());
            out.put("scene", dungeon.getSceneId());
            out.put("blocks", index.hasBlocks(dungeon.getSceneId()));
            out.put("playable", index.canPlayScene(dungeon.getSceneId()));
            dungeons.add(out);
        }

        // The steps that end at their marker, see ArrivalSteps.
        var arrival =
                ArrivalSteps.get().values().stream()
                        .flatMap(List::stream)
                        .map(ArrivalSteps.Goal::step)
                        .sorted()
                        .toList();

        var file = Path.of("build", "unplayable-quests.json");
        Files.createDirectories(file.getParent());
        Files.writeString(file, JsonUtils.encode(
                        Map.of("mains", mains, "dungeons", dungeons, "arrivalSteps", arrival)));
        assertFalse(mains.isEmpty());
    }
}
