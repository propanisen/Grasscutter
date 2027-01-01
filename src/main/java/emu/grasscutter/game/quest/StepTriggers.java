package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.game.quest.exec.*;
import emu.grasscutter.utils.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/**
 * Loads the scene groups that send the signal a quest step waits for.
 *
 * <p>The quest data does not name these groups, because their scripts were written later for steps
 * that stood still. {@code Server/quest_step_triggers.json} in the resource pack names the steps that
 * load each of them, tell it that they start, or change its suite.
 */
final class StepTriggers {
    static final String FILE = "Server/quest_step_triggers.json";

    record Trigger(int subId, int scene, int group, boolean start, int suite) {
        boolean loads() {
            return !start && suite == 0;
        }
    }

    private static volatile Map<Integer, List<Trigger>> triggers;

    private StepTriggers() {}

    static void onQuestStarted(GameQuest quest) {
        if (quest.getState() != QuestState.QUEST_STATE_UNFINISHED) return;
        var ofStep = all().getOrDefault(quest.getSubQuestId(), List.of());
        load(quest, ofStep);
        for (var trigger : ofStep) {
            var scene = String.valueOf(trigger.scene());
            if (trigger.start())
                new ExecNotifyGroupLua()
                        .execute(quest, null, scene, String.valueOf(trigger.group()));
            else if (trigger.suite() > 0)
                new ExecRefreshGroupSuite()
                        .execute(quest, null, scene, trigger.group() + "," + trigger.suite());
        }
    }

    /** For the steps that were already waiting before this existed. */
    static void resumeOnLogin(QuestManager manager) {
        for (var main : List.copyOf(manager.getMainQuests().values()))
            for (var quest : List.copyOf(main.getChildQuests().values()))
                if (!main.isFinished() && quest.getState() == QuestState.QUEST_STATE_UNFINISHED)
                    load(quest, all().getOrDefault(quest.getSubQuestId(), List.of()));
    }

    private static void load(GameQuest quest, List<Trigger> ofStep) {
        var registered = quest.getMainQuest().getQuestGroupSuites();
        for (var trigger : ofStep)
            if (trigger.loads()
                    && (registered == null
                            || registered.stream()
                                    .noneMatch(suite -> suite.getGroup() == trigger.group())))
                new ExecRegisterDynamicGroup()
                        .execute(
                                quest,
                                null,
                                String.valueOf(trigger.scene()),
                                String.valueOf(trigger.group()));
    }

    private static Map<Integer, List<Trigger>> all() {
        var loaded = triggers;
        if (loaded == null) triggers = loaded = read(FileUtils.getResourcePath(FILE));
        return loaded;
    }

    static Map<Integer, List<Trigger>> read(Path file) {
        if (!Files.isRegularFile(file)) return Map.of();
        try (var in = Files.newBufferedReader(file)) {
            var read = new HashMap<Integer, List<Trigger>>();
            for (var trigger : JsonUtils.loadToList(in, Trigger.class))
                read.computeIfAbsent(trigger.subId(), id -> new ArrayList<>()).add(trigger);
            return read;
        } catch (IOException | RuntimeException e) {
            Grasscutter.getLogger().error("Could not read the quest triggers in {}", file, e);
            return Map.of();
        }
    }
}
