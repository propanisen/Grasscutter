package emu.grasscutter.game.city;

import com.google.protobuf.GeneratedMessage;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.*;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.quest.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.FlowerLandReputationDataNotifyOuterClass.*;
import emu.grasscutter.net.proto.ReputationSnezDataNotifyOuterClass.*;
import emu.grasscutter.utils.*;
import java.util.*;
import java.util.function.*;

/**
 * The reputation of Nod-Krai (Selenic Chronicles) and Snezhnaya (Secret Tsarist Assignment). Both
 * have no points: they hand out one quest a week, in a fixed order and in parts. The parts of
 * Nod-Krai pay a reward of their own, those of Snezhnaya with their last quest.
 */
public final class WeeklyStories {
    public enum Series {
        SELENIC_CHRONICLES(6005, 600801, 601701),
        TSARIST_ASSIGNMENT(7022, 703301, 703702);

        /** Opens the page. */
        private final int openState;
        /** The global quest variables for the host leaving and coming back in the story. */
        private final int leaves, returns;

        Series(int openState, int leaves, int returns) {
            this.openState = openState;
            this.leaves = leaves;
            this.returns = returns;
        }
    }

    record Task(int id, int startQuest, List<Integer> mainQuests, Needs needs) {}

    /** The finished quests and the variables a repeatable quest waits for. */
    record Needs(List<Integer> finishedQuests, List<Need> variables) {
        static final Needs NONE = new Needs(List.of(), List.of());

        boolean areMet(IntPredicate questFinished, IntUnaryOperator variable) {
            return finishedQuests.stream().allMatch(questFinished::test)
                    && variables.stream().allMatch(v -> v.isMet(variable.applyAsInt(v.variable())));
        }
    }

    /** {@code compare} is -1 for less, 0 for equal, 1 for greater. */
    record Need(int variable, int value, int compare) {
        boolean isMet(int current) {
            return Integer.signum(Integer.compare(current, value)) == compare;
        }
    }

    record Part(int id, List<Task> tasks, int needVariable, int rewardId) {}

    /** All quests of a series; the ones outside the parts can be played again and again. */
    record Plan(List<Part> parts, List<Task> repeats) {}

    private WeeklyStories() {}

    public static boolean isOpenedBy(int openState) {
        return Arrays.stream(Series.values()).anyMatch(s -> s.openState == openState);
    }

    /** Whether finishing this main quest can change a series. */
    public static boolean concerns(int mainQuest) {
        return Arrays.stream(Series.values())
                .anyMatch(series ->
                        mainQuest == series.returns / 100
                                || mainQuest == series.leaves / 100
                                || tasks(plan(series)).stream()
                                        .anyMatch(t -> t.mainQuests().contains(mainQuest)));
    }

    /** Pays finished parts, hands out this week's quest and tells the client. */
    public static void refresh(Player player) {
        for (var series : Series.values())
            if (player.getProgressManager().getOpenState(series.openState) != 0)
                refresh(player, series);
    }

    private static synchronized void refresh(Player player, Series series) {
        var plan = plan(series);
        if (plan.parts().isEmpty()) return;
        var data = data(player, series);
        for (var part : plan.parts()) {
            if (part.rewardId() == 0
                    || data.getPaidParts().contains(part.id())
                    || !part.tasks().stream().allMatch(t -> isFinished(player, t))) continue;
            if (CityReputationManager.give(
                            player, List.of(part.rewardId()), ActionReason.FlowerLandReputation)
                    .isEmpty()) continue;
            data.getPaidParts().add(part.id());
            player.save();
        }
        long now = Utils.getCurrentSeconds();
        boolean away = isAway(player, series);
        var next = away ? null : next(player, plan, data);
        if (QuestManager.isQuestingActive()
                && next != null
                && current(player, plan) == null
                && data.getLastStart() < GameDay.weeklyResetTime(now)
                && start(player, plan, next)) {
            // A hidden quest ends as soon as the story allows it; the real one follows at once.
            if (!isHidden(next)) data.setLastStart(now);
            if (plan.repeats().contains(next)) data.getRepeated().put(next.id(), now);
            player.save();
        }
        send(player, series, plan, current(player, plan), next, away, now);
    }

    static boolean isHidden(Task task) {
        return task.mainQuests().stream()
                .map(id -> GameData.getMainQuestDataMap().get((int) id))
                .allMatch(quest -> quest != null && quest.isHidden());
    }

    private static boolean start(Player player, Plan plan, Task task) {
        var quests = player.getQuestManager();
        if (plan.repeats().contains(task)) task.mainQuests().forEach(quests::removeMainQuest);
        boolean started = quests.addQuest(task.startQuest()) != null;
        if (!started)
            Grasscutter.getLogger().warn("Weekly quest {} could not start", task.startQuest());
        return started;
    }

    private static void send(
            Player player, Series series, Plan plan, Task current, Task next, boolean away, long now) {
        var shown = current != null ? current : next;
        int part = partOf(plan, shown);
        int refresh = (int) GameDay.nextWeeklyResetTime(now);
        var finished =
                tasks(plan).stream().filter(t -> isFinished(player, t)).map(Task::id).toList();
        int state = away ? 1 : shown == null ? 2 : 0;
        int task = current == null ? 0 : current.id();
        switch (series) {
            case SELENIC_CHRONICLES ->
                    send(
                            player,
                            PacketOpcodes.FlowerLandReputationDataNotify,
                            FlowerLandReputationDataNotify.newBuilder()
                                    .setInfo(
                                            FlowerLandReputationInfo.newBuilder()
                                                    .addAllFinishedTaskList(finished)
                                                    .setCurGroupId(part)
                                                    .setStateValue(state)
                                                    .setCurTaskId(task)
                                                    .setUid(player.getUid())
                                                    .setNextRefreshTime(refresh))
                                    .build());
            case TSARIST_ASSIGNMENT ->
                    send(
                            player,
                            PacketOpcodes.ReputationSnezDataNotify,
                            ReputationSnezDataNotify.newBuilder()
                                    .setInfo(
                                            ReputationSnezInfo.newBuilder()
                                                    .addAllFinishedTaskList(finished)
                                                    .setCurrentStageId(part)
                                                    .setStateValue(state)
                                                    .setCurTaskId(task)
                                                    .setUid(player.getUid())
                                                    .setNextRefreshTime(refresh))
                                    .build());
        }
    }

    /** The part a quest belongs to; the last one for a repeatable quest. */
    static int partOf(Plan plan, Task task) {
        for (var part : plan.parts()) if (part.tasks().contains(task)) return part.id();
        return plan.parts().get(plan.parts().size() - 1).id();
    }

    // ---- the state of a player ----

    private static WeeklyStoryData data(Player player, Series series) {
        if (player.getWeeklyStories() == null) player.setWeeklyStories(new HashMap<>());
        return player.getWeeklyStories()
                .computeIfAbsent(series.name(), name -> new WeeklyStoryData());
    }

    private static boolean isFinished(Player player, int mainQuest) {
        var quest = player.getQuestManager().getMainQuestById(mainQuest);
        return quest != null && quest.isFinished();
    }

    private static boolean isFinished(Player player, Task task) {
        return task.mainQuests().stream().allMatch(id -> isFinished(player, id));
    }

    private static int variable(Player player, int id) {
        var value = player.getQuestManager().getQuestGlobalVarValue(id);
        return value == null ? 0 : value;
    }

    /** No quest sets these variables in the data, so the quest they belong to counts as well. */
    private static boolean isOpen(Player player, int variable) {
        return variable == 0
                || variable(player, variable) != 0
                || isFinished(player, variable / 100);
    }

    private static boolean isAway(Player player, Series series) {
        return variable(player, series.leaves) != 0 && !isOpen(player, series.returns);
    }

    private static Task current(Player player, Plan plan) {
        for (var task : tasks(plan))
            for (int id : task.mainQuests()) {
                var quest = player.getQuestManager().getMainQuestById(id);
                if (quest != null && !quest.isFinished()) return task;
            }
        return null;
    }

    private static Task next(Player player, Plan plan, WeeklyStoryData data) {
        return next(
                plan,
                task -> isFinished(player, task),
                part -> isOpen(player, part.needVariable()),
                needs -> needs.areMet(id -> isFinished(player, id), id -> variable(player, id)),
                data.getRepeated());
    }

    /** The first quest that is left, else the repeatable one that was played longest ago. */
    static Task next(
            Plan plan,
            Predicate<Task> finished,
            Predicate<Part> open,
            Predicate<Needs> met,
            Map<Integer, Long> repeated) {
        for (var part : plan.parts()) {
            var left = part.tasks().stream().filter(finished.negate()).findFirst();
            if (left.isEmpty()) continue;
            if (open.test(part)) return left.get();
            break;
        }
        return plan.repeats().stream()
                .filter(task -> met.test(task.needs()))
                .min(
                        Comparator.comparingLong((Task t) -> repeated.getOrDefault(t.id(), 0L))
                                .thenComparingInt(Task::id))
                .orElse(null);
    }

    // ---- the data ----

    private static List<Task> tasks(Plan plan) {
        var all = new ArrayList<Task>();
        plan.parts().forEach(p -> all.addAll(p.tasks()));
        all.addAll(plan.repeats());
        return all;
    }

    static Plan plan(Series series) {
        return series == Series.SELENIC_CHRONICLES
                ? selenic(
                        GameData.getFlowerLandReputationTaskGroupDataMap().values(),
                        GameData.getFlowerLandReputationTaskDataMap().values())
                : tsarist(
                        GameData.getReputationSnezStageDataMap().values(),
                        GameData.getReputationSnezQuestDataMap().values());
    }

    static Plan selenic(
            Collection<FlowerLandReputationTaskGroupData> groups,
            Collection<FlowerLandReputationTaskData> rows) {
        var tasks = new TreeMap<Integer, Task>();
        for (var row : rows)
            tasks.put(
                    row.getTaskId(),
                    new Task(
                            row.getTaskId(),
                            row.getStartQuestId(),
                            row.getParentQuestIdList(),
                            new Needs(row.getPreQuestIdList(), needs(row))));
        var parts =
                groups.stream()
                        .sorted(Comparator.comparingInt(FlowerLandReputationTaskGroupData::getGroupId))
                        .map(g ->
                                new Part(
                                        g.getGroupId(),
                                        g.getTaskIds().stream()
                                                .map(tasks::remove)
                                                .filter(Objects::nonNull)
                                                .toList(),
                                        g.getNeedVariable(),
                                        g.getRewardId()))
                        .toList();
        return new Plan(parts, List.copyOf(tasks.values()));
    }

    /** The conditions of a task all have to hold; one can name several variables. */
    private static List<Need> needs(FlowerLandReputationTaskData row) {
        var needs = new ArrayList<Need>();
        for (var condition : row.getConditions()) {
            if (condition.getType().isEmpty()) continue;
            int compare =
                    condition.getType().endsWith("_LESS")
                            ? -1
                            : condition.getType().endsWith("_GREATER") ? 1 : 0;
            for (var text : condition.getParam())
                for (var pair : text.split(";")) {
                    var values = pair.split(",");
                    if (values.length == 2)
                        needs.add(
                                new Need(
                                        Integer.parseInt(values[0]),
                                        Integer.parseInt(values[1]),
                                        compare));
                }
        }
        return needs;
    }

    /** Only the first stage names its quests; the others belong to the stage after it. */
    static Plan tsarist(
            Collection<ReputationSnezStageData> stages, Collection<ReputationSnezQuestData> rows) {
        var tasks = new TreeMap<Integer, Task>();
        for (var row : rows)
            tasks.put(
                    row.getTaskId(),
                    new Task(
                            row.getTaskId(),
                            row.getStartQuestId(),
                            List.of(row.getStartQuestId() / 100),
                            Needs.NONE));
        var named = new HashSet<Integer>();
        stages.forEach(s -> named.addAll(s.getTaskIds()));
        var rest = tasks.values().stream().filter(t -> !named.contains(t.id())).toList();
        var parts = new ArrayList<Part>();
        for (var stage :
                stages.stream()
                        .sorted(Comparator.comparingInt(ReputationSnezStageData::getStageId))
                        .toList()) {
            var own = stage.getTaskIds().stream().map(tasks::get).filter(Objects::nonNull).toList();
            if (own.isEmpty()) {
                own = rest;
                rest = List.of();
            }
            if (!own.isEmpty()) parts.add(new Part(stage.getStageId(), own, 0, 0));
        }
        return new Plan(parts, List.of());
    }

    private static void send(Player player, int opcode, GeneratedMessage message) {
        var packet = new BasePacket(opcode);
        packet.setData(message.toByteArray());
        player.sendPacket(packet);
    }
}
