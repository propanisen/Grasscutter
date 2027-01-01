package emu.grasscutter.game.quest;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.entity.EntityMonster;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.quest.enums.*;
import emu.grasscutter.game.talk.exec.ExecNotifyGroupLuaTalkFinish;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.game.world.SceneDummyPoints;
import emu.grasscutter.scripts.SceneScriptIndex;
import emu.grasscutter.utils.Utils;
import it.unimi.dsi.fastutil.ints.*;
import java.util.*;
import java.util.function.BiFunction;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Quest steps that wait for a notify no script sends, although the quest log shows a marker for
 * them: the resources lack the script that would run the scene there, and the quest stood still
 * for good. For these steps the server sends the notify when the player reaches the marker.
 *
 * <p>Only the missing notify is replaced; every other condition of the step stays. Enemies of the
 * step's own groups have to be defeated first. Steps that stand for a failure or reset the quest
 * are never touched, nor are steps without a marker and event quests. A hidden step counts when a
 * step with a marker in the same quest waits for the same notify.
 */
public final class ArrivalSteps {
    /** A step's marker and what is sent there. */
    record Goal(
            int step,
            int scene,
            float x,
            float y,
            float z,
            float radius,
            Map<String, Integer> notifies,
            IntSet groups) {
        boolean reached(Position position) {
            float dx = position.getX() - this.x;
            float dz = position.getZ() - this.z;
            return dx * dx + dz * dz <= this.radius * this.radius
                    && Math.abs(position.getY() - this.y) <= Math.max(this.radius, MAX_HEIGHT);
        }
    }

    // "[20343_539:-1836.734,26.370,5710.213]", with or without a rotation behind the position.
    private static final Pattern MARKER =
            Pattern.compile("\\[(\\d+)(?:_\\d+)?:([-\\d.]+),([-\\d.]+),([-\\d.]+)[,\\]].*");
    // "7603.89:236.1132:8269.463"
    private static final Pattern THING =
            Pattern.compile("(-?\\d+(?:\\.\\d+)?):(-?\\d+(?:\\.\\d+)?):(-?\\d+(?:\\.\\d+)?)");
    private static final Pattern FAILURE = Pattern.compile("fail", Pattern.CASE_INSENSITIVE);
    private static final Pattern GROUP = Pattern.compile("(?<!\\d)\\d{9}(?!\\d)");
    private static final Set<QuestType> TYPES =
            EnumSet.of(QuestType.AQ, QuestType.LQ, QuestType.WQ, QuestType.IQ);
    // The marker's own radius can be the whole search area; the step ends near its middle.
    private static final float MIN_RADIUS = 10;
    private static final float MAX_RADIUS = 25;
    private static final float THING_RADIUS = 5;
    private static final float MAX_HEIGHT = 15;
    private static final float ENEMY_RANGE = 60;
    // Long enough to read the step, and so that several steps at one place do not rush by.
    static final int MIN_SECONDS = 6;

    private static volatile Int2ObjectMap<List<Goal>> goals;

    /** Finds a named point of a scene. */
    static BiFunction<Integer, String, Position> points = new SceneDummyPoints()::resolve;

    private ArrivalSteps() {}

    /** The markers by scene, built from the loaded resources on first use. */
    static Int2ObjectMap<List<Goal>> get() {
        var table = goals;
        if (table == null) {
            synchronized (ArrivalSteps.class) {
                table = goals;
                if (table == null) {
                    table = fromGameData();
                    goals = table;
                }
            }
        }
        return table;
    }

    /** Builds the table at server start, so that no player's tick has to wait for it. */
    public static void load() {
        int steps = get().values().stream().mapToInt(List::size).sum();
        Grasscutter.getLogger()
                .info("Quest steps without their script that end at their marker: {}.", steps);
    }

    private static Int2ObjectMap<List<Goal>> fromGameData() {
        var unplayable = UnplayableQuests.get();
        var solved =
                ExecNotifyGroupLuaTalkFinish.answeredSteps(
                        GameData.getTalkConfigDataMap().values());
        // These end as soon as they start.
        for (var step : GameData.getQuestDataMap().values()) {
            var main = GameData.getMainQuestDataMap().get(step.getMainId());
            if (main != null
                    && unplayable.reason(step.getSubId()) != null
                    && UnplayableQuests.skipsSteps(UnplayableQuests.typeOf(main)))
                solved.add(step.getSubId());
        }
        return build(
                GameData.getQuestDataMap().values(),
                SceneScriptIndex.get(),
                main -> {
                    var data = GameData.getMainQuestDataMap().get(main);
                    return data == null || unplayable.isBlocked(main)
                            ? null
                            : UnplayableQuests.typeOf(data);
                },
                solved);
    }

    static Int2ObjectMap<List<Goal>> build(
            Collection<QuestData> steps,
            SceneScriptIndex index,
            IntFunction<QuestType> typeOf,
            Set<Integer> solved) {
        var needed = neededSteps(steps);
        var table = new Int2ObjectOpenHashMap<List<Goal>>();
        for (var step : steps) {
            if (!needed.contains(step.getSubId())
                    || solved.contains(step.getSubId())
                    || !TYPES.contains(orEvent(typeOf.apply(step.getMainId())))) continue;
            var goal = goalOf(step, index);
            if (goal == null) goal = sharedGoal(step, steps, index);
            if (goal != null)
                table.computeIfAbsent(goal.scene(), scene -> new ArrayList<>()).add(goal);
        }
        return table;
    }

    private static QuestType orEvent(QuestType type) {
        return type == null ? QuestType.EQ : type;
    }

    /** Whether the signal stands for a lost game, which nobody may send by itself. */
    static boolean isFailure(String notify) {
        return FAILURE.matcher(notify).find();
    }

    /** The steps whose end another step cannot start without, and those that end their quest. */
    static IntSet neededSteps(Collection<QuestData> steps) {
        var needed = new IntOpenHashSet();
        for (var step : steps) {
            if (step.isFinishParent()) needed.add(step.getSubId());
            if (step.getAcceptCond() == null
                    || step.getAcceptCondComb() == LogicType.LOGIC_OR) continue;
            for (var cond : step.getAcceptCond()) {
                if (cond != null
                        && cond.getType() == QuestCond.QUEST_COND_STATE_EQUAL
                        && cond.getParam() != null
                        && cond.getParam().length > 1
                        && cond.getParam()[1] == QuestState.QUEST_STATE_FINISHED.getValue())
                    needed.add(cond.getParam()[0]);
            }
        }
        return needed;
    }

    /**
     * The marker of a hidden step, taken from a step of its quest that waits for the same notify: a
     * game of hide and seek counts each hiding place in a hidden step first, then in the shown one.
     */
    static Goal sharedGoal(QuestData step, Collection<QuestData> steps, SceneScriptIndex index) {
        if (!step.isHidden() || resets(step)) return null;
        var missing = ExecNotifyGroupLuaTalkFinish.missingNotifies(step, index);
        if (missing.isEmpty() || missing.stream().anyMatch(ArrivalSteps::isFailure))
            return null;
        for (var other : steps) {
            if (other.getMainId() != step.getMainId() || other == step) continue;
            var goal = goalOf(other, index);
            if (goal == null || !goal.notifies().keySet().containsAll(missing)) continue;
            var notifies = new LinkedHashMap<String, Integer>();
            for (var cond : step.getFinishCond())
                if (missing.contains(cond.getParamStr()))
                    notifies.put(cond.getParamStr(), Math.max(1, cond.getCount()));
            return new Goal(
                    step.getSubId(),
                    goal.scene(),
                    goal.x(),
                    goal.y(),
                    goal.z(),
                    goal.radius(),
                    notifies,
                    goal.groups());
        }
        return null;
    }

    /** The marker of a step that can only end there, or null. */
    static Goal goalOf(QuestData step, SceneScriptIndex index) {
        if (step.isHidden() || step.getGuide() == null || resets(step)) return null;
        var missing = ExecNotifyGroupLuaTalkFinish.missingNotifies(step, index);
        if (missing.isEmpty() || missing.stream().anyMatch(ArrivalSteps::isFailure))
            return null;
        // One of several ways, and another one works.
        if (step.getFinishCondComb() == LogicType.LOGIC_OR
                && missing.size() < step.getFinishCond().size()) return null;
        var params = step.getGuide().getParam();
        if (params == null || params.isEmpty() || params.get(0) == null) return null;
        var place = placeOf(params, step.getGuide().getGuideScene());
        if (place == null) return null;

        var groups = ownGroups(step);
        for (var name : missing) {
            var group = GROUP.matcher(name.length() > 9 ? name.substring(0, 9) : name);
            if (!group.matches()) continue;
            int id = Integer.parseInt(group.group());
            // The script puts its names together: it may well send this one.
            if (index.hasGroup(id) && index.buildsNotifyNames(id)) return null;
            groups.add(id);
        }
        var notifies = new LinkedHashMap<String, Integer>();
        for (var cond : step.getFinishCond())
            if (missing.contains(cond.getParamStr()))
                notifies.put(cond.getParamStr(), Math.max(1, cond.getCount()));
        return new Goal(
                step.getSubId(),
                place.scene(),
                place.position().getX(),
                place.position().getY(),
                place.position().getZ(),
                radius(params),
                notifies,
                groups);
    }

    private record Place(int scene, Position position) {}

    /**
     * Newer quests write the position into the marker, older ones name a point of the scene. The
     * marker of a thing has its group, its number there and its position.
     */
    private static Place placeOf(List<String> params, int scene) {
        var text = params.get(0);
        if (isThing(params)) {
            var thing = THING.matcher(params.get(2));
            return thing.matches() && scene > 0 ? new Place(scene, position(thing, 1)) : null;
        }
        var marker = MARKER.matcher(text);
        if (!marker.matches()) {
            var point = text.matches("Q\\d+_\\w+") ? points.apply(scene, text) : null;
            return point == null ? null : new Place(scene, point);
        }
        try {
            return new Place(Integer.parseInt(marker.group(1)), position(marker, 2));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static boolean isThing(List<String> params) {
        return params.size() > 2
                && params.get(2) != null
                && THING.matcher(params.get(2)).matches();
    }

    private static Position position(Matcher numbers, int first) {
        return new Position(
                Float.parseFloat(numbers.group(first)),
                Float.parseFloat(numbers.group(first + 1)),
                Float.parseFloat(numbers.group(first + 2)));
    }

    private static float radius(List<String> params) {
        float radius = 0;
        if (isThing(params)) return THING_RADIUS;
        if (params.size() > 1 && params.get(1) != null) {
            try {
                radius = Float.parseFloat(params.get(1).split(",")[0].trim());
            } catch (NumberFormatException ignored) {
                // No radius given.
            }
        }
        return Math.max(MIN_RADIUS, Math.min(MAX_RADIUS, radius));
    }

    private static boolean resets(QuestData step) {
        return step.getFinishExec() != null
                && step.getFinishExec().stream()
                        .anyMatch(
                                exec ->
                                        exec != null
                                                && (exec.getType()
                                                                == QuestExec
                                                                        .QUEST_EXEC_ROLLBACK_QUEST
                                                        || exec.getType()
                                                                == QuestExec
                                                                        .QUEST_EXEC_ROLLBACK_PARENT_QUEST));
    }

    /** The groups the step brings in when it starts. */
    private static IntSet ownGroups(QuestData step) {
        var groups = new IntOpenHashSet();
        if (step.getBeginExec() == null) return groups;
        for (var exec : step.getBeginExec()) {
            if (exec == null || exec.getParam() == null) continue;
            for (var param : exec.getParam()) {
                if (param == null) continue;
                var group = GROUP.matcher(param);
                while (group.find()) groups.add(Integer.parseInt(group.group()));
            }
        }
        return groups;
    }

    static int missing(int needed, int counted) {
        return Math.max(0, needed - Math.max(0, counted));
    }

    /** Once a second for every player. */
    public static void onTick(Player player) {
        var scene = player.getScene();
        if (scene == null
                || player.getSceneLoadState() != Player.SceneLoadState.LOADED
                || player.getWorld() == null
                || player.getWorld().getHost() != player) return;
        var here = get().get(scene.getId());
        if (here == null) return;
        for (var goal : here) {
            if (!goal.reached(player.getPosition())) continue;
            var quest = player.getQuestManager().getQuestById(goal.step());
            if (quest == null
                    || quest.getState() != QuestState.QUEST_STATE_UNFINISHED
                    || quest.getMainQuest().isFinished()
                    || Utils.getCurrentSeconds() - quest.getStartTime() < MIN_SECONDS) continue;
            if (enemiesLeft(player, goal)) continue;
            send(player, goal, quest);
        }
    }

    private static boolean enemiesLeft(Player player, Goal goal) {
        if (goal.groups().isEmpty()) return false;
        return player.getScene().getEntities().values().stream()
                .anyMatch(
                        entity ->
                                entity instanceof EntityMonster
                                        && entity.isAlive()
                                        && goal.groups().contains(entity.getGroupId())
                                        && entity.getPosition()
                                                        .computeDistance(player.getPosition())
                                                <= ENEMY_RANGE);
    }

    /**
     * A step that is played again still has the count of the first time, which alone does not end it.
     * So the event goes out once per start, with nothing added to the count.
     */
    private static void send(Player player, Goal goal, GameQuest quest) {
        var progress = player.getPlayerProgress();
        boolean first = quest.firstArrivalSinceStart();
        for (var notify : goal.notifies().entrySet()) {
            var name = notify.getKey();
            int open = missing(notify.getValue(), progress.getCurrentProgress(name));
            if (open == 0 && !first) continue; // the step waits for something else
            Grasscutter.getLogger()
                    .info(
                            "Quest step {} of uid {}: marker reached, sending the missing notify"
                                    + " {}.",
                            goal.step(),
                            player.getUid(),
                            name);
            if (open > 0) progress.addToCurrentProgress(name, open);
            var quests = player.getQuestManager();
            quests.queueEvent(QuestCond.QUEST_COND_LUA_NOTIFY, name, 0);
            quests.queueEvent(QuestContent.QUEST_CONTENT_LUA_NOTIFY, name, 0);
        }
    }
}
