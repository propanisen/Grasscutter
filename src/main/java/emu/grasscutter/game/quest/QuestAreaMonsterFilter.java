package emu.grasscutter.game.quest;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.enums.QuestContent;
import emu.grasscutter.game.quest.enums.QuestExec;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.scripts.data.SceneGroup;
import java.util.*;
import java.util.function.IntFunction;
import java.util.regex.Pattern;

/**
 * Keeps ordinary open-world monsters away from the place a running quest step leads to.
 *
 * <p>In the official game the area around a quest target is free of enemies that do not belong to
 * the quest: quest groups replace the open-world groups there or switch them to empty suites. Many
 * of those replacement groups and suites are missing from the resource packs, so on this server the
 * normal monsters stay and stand around the quest. This filter is a server rule that stands in for
 * it: while a step with a map marker is running, monsters of groups that do not belong to any
 * running quest are not spawned within a radius (questing.monsterFreeRadius, {@link
 * #DEFAULT_RADIUS} metres by default) (measured on the map, height ignored) of a group the step
 * works with.
 *
 * <p>The exact marker position is client data (the quest names it, e.g. {@code Q303102_guide}). The
 * server only knows the groups a step uses: the groups in its begin and finish actions and finish
 * conditions, the group of a trigger it waits for, and the groups its main quest has loaded. Their
 * positions stand in for the marker.
 */
public final class QuestAreaMonsterFilter {
    /** Default metres around a quest group in which open-world monsters are not spawned. */
    public static final double DEFAULT_RADIUS = 100.0;

    private static final Pattern NUMBER = Pattern.compile("\\d{9}");
    private static final QuestAreaMonsterFilter NONE =
            new QuestAreaMonsterFilter(Set.of(), List.of(), 0);

    private final Set<Integer> questGroups;
    private final List<Position> centers;
    private final double radius;

    QuestAreaMonsterFilter(Set<Integer> questGroups, List<Position> centers, double radius) {
        this.questGroups = questGroups;
        this.centers = centers;
        this.radius = radius;
    }

    /** A filter that lets every monster spawn. */
    public static QuestAreaMonsterFilter none() {
        return NONE;
    }

    /**
     * The quest areas of all players in a scene.
     *
     * @param sceneId The scene the monsters spawn in.
     * @param players The players in that scene.
     * @param lookup Finds a group's metadata in the scene without loading it, or null.
     */
    public static QuestAreaMonsterFilter of(
            int sceneId,
            Collection<Player> players,
            IntFunction<SceneGroup> lookup,
            double radius) {
        if (radius <= 0) return NONE;
        var groups = new HashSet<Integer>();
        for (var player : players) {
            var manager = player.getQuestManager();
            if (manager == null) continue;
            for (var main : manager.getActiveMainQuests()) collect(main, sceneId, groups);
        }
        return of(groups, lookup, radius);
    }

    static QuestAreaMonsterFilter of(
            Set<Integer> groups, IntFunction<SceneGroup> lookup, double radius) {
        if (groups.isEmpty()) return NONE;
        var centers = new ArrayList<Position>();
        for (int id : groups) {
            var group = lookup.apply(id);
            if (group != null && group.pos != null) centers.add(group.pos);
        }
        return new QuestAreaMonsterFilter(Set.copyOf(groups), List.copyOf(centers), radius);
    }

    private static void collect(GameMainQuest main, int sceneId, Set<Integer> groups) {
        if (main.getChildQuests() == null) return;
        boolean guided = false;
        for (var quest : main.getChildQuests().values()) {
            if (quest.getState() != QuestState.QUEST_STATE_UNFINISHED) continue;
            var data = quest.getQuestData();
            if (data == null || !hasMarker(data)) continue;
            guided = true;
            groups.addAll(groupIds(data, sceneId));
        }
        if (!guided) return;
        // A group that a step still to come unregisters is the quest's right now, even when no
        // running step names it (e.g. the photo bears of Snezhnaya Act I, 133700004, removed by
        // step 701109 while the wild bears of 133700017 stand on the same spot).
        for (var quest : main.getChildQuests().values()) {
            var state = quest.getState();
            if (state != QuestState.QUEST_STATE_UNSTARTED
                    && state != QuestState.QUEST_STATE_UNFINISHED) continue;
            var data = quest.getQuestData();
            if (data != null) groups.addAll(unregisteredGroups(data));
        }
        if (main.getQuestGroupSuites() == null) return;
        for (var suite : main.getQuestGroupSuites())
            if (suite.getScene() == sceneId) groups.add(suite.getGroup());
    }

    /** Groups a step unregisters when it finishes or fails. */
    static Set<Integer> unregisteredGroups(QuestData data) {
        var ids = new HashSet<Integer>();
        for (var list : Arrays.asList(data.getFinishExec(), data.getFailExec()))
            if (list != null)
                for (var exec : list)
                    if (exec != null
                            && exec.getType() == QuestExec.QUEST_EXEC_UNREGISTER_DYNAMIC_GROUP
                            && exec.getParam() != null)
                        for (var param : exec.getParam()) numbers(param, ids);
        return ids;
    }

    /** Whether the step shows a marker. Hidden helper steps have no guide and are left out. */
    static boolean hasMarker(QuestData data) {
        var guide = data.getGuide();
        return guide != null && guide.getType() != null && !guide.getType().isEmpty();
    }

    /** The groups a step works with in the given scene. */
    static Set<Integer> groupIds(QuestData data, int sceneId) {
        var ids = new HashSet<Integer>();
        for (var list : Arrays.asList(data.getBeginExec(), data.getFinishExec()))
            if (list != null)
                for (var exec : list)
                    if (exec != null && exec.getParam() != null)
                        for (var param : exec.getParam()) numbers(param, ids);
        if (data.getFinishCond() != null)
            for (var cond : data.getFinishCond()) {
                if (cond == null || cond.getParam() == null) continue;
                if (cond.getType() == QuestContent.QUEST_CONTENT_TRIGGER_FIRE) {
                    var trigger = GameData.getTriggerExcelConfigDataMap().get(cond.getParam()[0]);
                    if (trigger != null && trigger.getSceneId() == sceneId)
                        ids.add(trigger.getGroupId());
                    continue;
                }
                for (int value : cond.getParam()) if (isGroupId(value)) ids.add(value);
            }
        return ids;
    }

    /** Group ids in an action parameter such as {@code "3;133302744,2"}. */
    static void numbers(String param, Set<Integer> out) {
        if (param == null) return;
        var matcher = NUMBER.matcher(param);
        while (matcher.find()) {
            int start = matcher.start(), end = matcher.end();
            if (start > 0 && Character.isDigit(param.charAt(start - 1))) continue;
            if (end < param.length() && Character.isDigit(param.charAt(end))) continue;
            int value = Integer.parseInt(matcher.group());
            if (isGroupId(value)) out.add(value);
        }
    }

    static boolean isGroupId(int value) {
        return value >= 100_000_000 && value <= 999_999_999;
    }

    public double getRadius() {
        return this.radius;
    }

    /** Whether nothing is filtered. */
    public boolean isEmpty() {
        return this.centers.isEmpty();
    }

    /**
     * Whether a monster of this group at this position must not spawn. Quest groups and groups
     * loaded on demand (quests, events, challenges) always spawn.
     */
    public boolean blocks(SceneGroup group, Position pos) {
        if (this.centers.isEmpty() || group == null || pos == null) return false;
        if (group.dynamic_load || this.questGroups.contains(group.id)) return false;
        for (var center : this.centers) {
            double dx = center.getX() - pos.getX();
            double dz = center.getZ() - pos.getZ();
            if (dx * dx + dz * dz <= this.radius * this.radius) return true;
        }
        return false;
    }
}
