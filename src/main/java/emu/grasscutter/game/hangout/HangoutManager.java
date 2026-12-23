package emu.grasscutter.game.hangout;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.CoopChapterData;
import emu.grasscutter.data.excels.CoopChapterData.CoopCondition;
import emu.grasscutter.data.excels.CoopPointData;
import emu.grasscutter.game.inventory.GameItem;
import emu.grasscutter.game.player.BasePlayerManager;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.quest.GameMainQuest;
import emu.grasscutter.game.quest.GameQuest;
import emu.grasscutter.game.quest.QuestManager;
import emu.grasscutter.game.quest.StoryQuestLines;
import emu.grasscutter.game.quest.enums.QuestCond;
import emu.grasscutter.game.quest.enums.QuestContent;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.net.proto.CoopCgOuterClass.CoopCg;
import emu.grasscutter.net.proto.CoopChapterOuterClass.CoopChapter;
import emu.grasscutter.net.proto.CoopPointOuterClass.CoopPoint;
import emu.grasscutter.net.proto.CoopRewardOuterClass.CoopReward;
import emu.grasscutter.net.proto.MainCoopOuterClass.MainCoop;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.packet.send.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Hangout Events: one evening with a character, told in points that branch into several endings.
 *
 * <p>The client plays the talks and reports each save point it passes; the quest steps of the
 * chapter wait for these reports. The server keeps what was reached and lets the player start again
 * at every point seen before: when a point opens, {@link HangoutRecord.Snapshot} notes which steps
 * were finished, and starting it again puts the quests of the chapter back to that.
 *
 * <p>All changes run on the quest event thread, in order with the quest steps they move.
 */
public class HangoutManager extends BasePlayerManager {
    /** Steps are being put back next to a point started again; they open nothing new. */
    private boolean restoring;

    public HangoutManager(Player player) {
        super(player);
    }

    /* Reading. */

    HangoutRecord record(int chapterId) {
        var record = player.getHangouts().get(chapterId);
        return record != null ? record : new HangoutRecord();
    }

    /** Whether the player passed this save point in the run they are in. */
    public boolean reachedSavePoint(int chapterId, int savePoint) {
        var record = record(chapterId);
        return record.active && record.savePoints != null && record.savePoints.contains(savePoint);
    }

    /**
     * Whether a quest step may start now. The steps of a chapter wait until the player opens it:
     * many only wait for other steps, and would otherwise start again by themselves after a run was
     * given up or put back to an earlier point.
     */
    public boolean allowsQuest(int mainQuestId) {
        int chapterId = HangoutData.get().chapterOfQuest(mainQuestId);
        return chapterId == 0 || record(chapterId).active;
    }

    /** The chapter whose run is open, or 0. Only one can be. */
    int openChapter() {
        for (var entry : player.getHangouts().entrySet())
            if (entry.getValue().active && entry.getValue().currentPoint != 0)
                return entry.getKey();
        return 0;
    }

    public int getCurrentPoint() {
        int chapterId = openChapter();
        return chapterId == 0 ? 0 : record(chapterId).currentPoint;
    }

    public List<Integer> getViewedChapters() {
        return player.getHangouts().entrySet().stream()
                .filter(entry -> entry.getValue().viewed)
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
    }

    boolean meets(CoopCondition condition) {
        if (condition == null || condition.getType() == null) return true;
        int[] args = condition.getArgs();
        int arg = args == null || args.length == 0 ? 0 : args[0];
        return switch (condition.getType()) {
            case "COOP_COND_NONE" -> true;
            case "COOP_COND_PLAYER_LEVEL" -> player.getLevel() >= arg;
            case "COOP_COND_FINISH_QUEST" -> {
                // Kaeya's chapter waits for 46308, but quest 463 closes at 46305.
                yield StoryQuestLines.isDone(player.getQuestManager(), arg);
            }
            case "COOP_COND_CHAPTER_END_ALL_FINISH" -> {
                int total = countEndings(arg, null);
                yield total > 0 && countEndings(arg, record(arg)) >= total;
            }
            case "COOP_COND_CHAPTER_END_FINISH_COUNT" -> args.length > 1
                    && countEndings(arg, record(arg)) >= args[1];
            case "COOP_COND_COOP_POINT_FINISH" -> {
                var point = GameData.getCoopPointDataMap().get(arg);
                if (point == null) yield false;
                var finished = record(point.getChapterId()).finishedPoints;
                yield finished != null && finished.contains(arg);
            }
            default -> false;
        };
    }

    boolean meetsAll(List<CoopCondition> conditions) {
        return conditions == null || conditions.stream().allMatch(this::meets);
    }

    /** The ending points of a chapter: all of them, or those finished in {@code record}. */
    private static int countEndings(int chapterId, HangoutRecord record) {
        return (int)
                HangoutData.get().pointsOf(chapterId).stream()
                        .filter(HangoutData::isEnd)
                        .filter(point ->
                                record == null
                                        || (record.finishedPoints != null
                                                && record.finishedPoints.contains(point.getId())))
                        .count();
    }

    /* Requests of the client. */

    public void unlockChapter(int chapterId) {
        run(() -> {
            var chapter = GameData.getCoopChapterDataMap().get(chapterId);
            int result = Retcode.RET_FAIL_VALUE;
            if (chapter != null && record(chapterId).unlocked) {
                result = 0;
            } else if (chapter != null && meetsAll(chapter.getUnlockCond())) {
                if (chapter.getOpenMaterialId() == 0
                        || player.getInventory()
                                .payItem(chapter.getOpenMaterialId(), chapter.getOpenMaterialNum())) {
                    change(chapterId, record -> record.unlocked = true);
                    result = 0;
                }
            }
            if (result == 0)
                player.sendPacket(new PacketCoopChapterUpdateNotify(chapterProto(chapter)));
            player.sendPacket(new PacketUnlockCoopChapterRsp(chapterId, result));
        });
    }

    public void setViewed(int chapterId) {
        run(() -> {
            boolean known = GameData.getCoopChapterDataMap().containsKey(chapterId);
            if (known) change(chapterId, record -> record.viewed = true);
            player.sendPacket(
                    new PacketSetCoopChapterViewedRsp(
                            chapterId, known ? 0 : Retcode.RET_FAIL_VALUE));
        });
    }

    public void takeReward(int rewardConfigId) {
        run(() -> {
            var data = GameData.getCoopRewardDataMap().get(rewardConfigId);
            int result = Retcode.RET_FAIL_VALUE;
            if (data != null && rewardState(data.getChapterId(), data.getId()) == CoopReward.State.State_UNLOCK) {
                var reward = GameData.getRewardDataMap().get(data.getRewardId());
                if (reward != null) {
                    change(
                            data.getChapterId(),
                            record -> HangoutRecord.add(record.takenRewards, data.getId()));
                    var items =
                            reward.getAllRewardItems().stream()
                                    .map(item -> new GameItem(item.getId(), item.getCount()))
                                    .toList();
                    player.getInventory().addItems(items, ActionReason.TakeCoopReward);
                    result = 0;
                }
            }
            if (result == 0)
                player.sendPacket(
                        new PacketCoopRewardUpdateNotify(rewardProtos(data.getChapterId())));
            player.sendPacket(new PacketTakeCoopRewardRsp(rewardConfigId, result));
        });
    }

    public void startPoint(int pointId) {
        run(() -> {
            var point = GameData.getCoopPointDataMap().get(pointId);
            if (point == null || !mayStart(point) || !QuestManager.isQuestingActive()) {
                player.sendPacket(new PacketStartCoopPointRsp(pointId, Retcode.RET_FAIL_VALUE));
                return;
            }

            int chapterId = point.getChapterId();
            var before = record(chapterId);
            // The point is being played already: go on, do not take its progress away.
            boolean goOn = before.active && before.currentPoint == pointId && hasRunningStep(chapterId);
            if (!goOn) {
                int other = openChapter();
                if (other != 0 && other != chapterId) giveUp(other);

                var snapshot = before.snapshots == null ? null : before.snapshots.get(pointId);
                resetQuests(chapterId, snapshot);
                change(chapterId, record -> {
                    record.active = true;
                    record.currentPoint = pointId;
                    record.confidence =
                            snapshot != null
                                    ? snapshot.confidence
                                    : HangoutData.get().confidenceOf(chapterId);
                    record.savePoints =
                            snapshot != null && snapshot.savePoints != null
                                    ? new ArrayList<>(snapshot.savePoints)
                                    : new ArrayList<>();
                    HangoutRecord.add(record.startedPoints, pointId);
                });
            }

            player.sendPacket(new PacketStartCoopPointRsp(pointId, mainProto(chapterId)));
            sendProgress(point);
            if (goOn) return;

            var quests = player.getQuestManager();
            int step = point.getAcceptQuest();
            if (HangoutData.isStart(point))
                quests.triggerEvent(QuestCond.QUEST_COND_MAIN_COOP_START, "", chapterId, 0);
            // A later point has no start condition for being opened from the menu.
            var opened = quests.getQuestById(step);
            if (opened == null || opened.getState() == QuestState.QUEST_STATE_UNSTARTED)
                quests.addQuest(step);
            var snapshot = before.snapshots == null ? null : before.snapshots.get(pointId);
            if (snapshot == null || snapshot.runningSteps == null) return;
            restoring = true;
            try {
                for (int running : snapshot.runningSteps) {
                    var beside = quests.getQuestById(running);
                    if (running != step
                            && (beside == null
                                    || beside.getState() == QuestState.QUEST_STATE_UNSTARTED))
                        quests.addQuest(running);
                }
            } finally {
                restoring = false;
            }
        });
    }

    /**
     * The client passed a save point: a talk choice, the end of a scene or an ending. Steps that
     * wait for exactly this save point see it before those that wait (or fail) for any.
     */
    public void saveProgress(int chapterId, int savePoint, int confidence) {
        run(() -> {
            var before = record(chapterId);
            if (!before.active) {
                player.sendPacket(
                        new PacketSaveMainCoopRsp(chapterId, List.of(), Retcode.RET_FAIL_VALUE));
                return;
            }
            change(chapterId, record -> {
                HangoutRecord.add(record.savePoints, savePoint);
                record.confidence = confidence;
            });
            player.sendPacket(
                    new PacketSaveMainCoopRsp(chapterId, record(chapterId).savePoints, 0));

            var quests = player.getQuestManager();
            quests.triggerEvent(
                    QuestContent.QUEST_CONTENT_MAIN_COOP_ENTER_SAVE_POINT, "", chapterId, savePoint);
            quests.triggerEvent(
                    QuestContent.QUEST_CONTENT_MAIN_COOP_ENTER_ANY_SAVE_POINT,
                    "",
                    chapterId,
                    savePoint);
            quests.triggerEvent(
                    QuestCond.QUEST_COND_MAIN_COOP_ENTER_SAVE_POINT, "", chapterId, savePoint);
            reachEnding(chapterId, savePoint);
        });
    }

    public void finishChapter(int chapterId, int savePoint) {
        run(() -> {
            boolean ending = HangoutData.get().endingOf(chapterId, savePoint) != 0;
            boolean known = ending && record(chapterId).active;
            if (known) reachEnding(chapterId, savePoint);
            player.sendPacket(
                    new PacketFinishMainCoopRsp(
                            chapterId, savePoint, known ? 0 : Retcode.RET_FAIL_VALUE));
        });
    }

    public void cancelChapter(int chapterId) {
        run(() -> {
            boolean known = record(chapterId).active;
            if (known) giveUp(chapterId);
            player.sendPacket(
                    new PacketCancelCoopTaskRsp(chapterId, known ? 0 : Retcode.RET_FAIL_VALUE));
        });
    }

    /* Called by the quests. */

    /** A quest step is about to start: note how things stand if it opens a point. */
    public void beforeQuestStart(GameQuest step) {
        var data = HangoutData.get();
        int chapter = data.chapterOfQuest(step.getMainQuestId());
        if (chapter == 0) return;
        // Faruzan's story goes on after two of its endings, and those close the parent quest.
        if (record(chapter).active && step.getMainQuest().isFinished())
            step.getMainQuest().reopen();
        var point = data.pointOpenedBy(step.getSubQuestId());
        if (point == null || restoring) return;
        int chapterId = point.getChapterId();
        var record = record(chapterId);
        if (!record.active) return;
        boolean noted = record.snapshots != null && record.snapshots.containsKey(point.getId());
        // Started again inside the same run (after a failure or a login): the first note stands.
        if (noted && record.currentPoint == point.getId()) return;

        var snapshot = snapshot(chapterId);
        var previous = GameData.getCoopPointDataMap().get(record.currentPoint);
        change(chapterId, changed -> {
            changed.snapshots.put(point.getId(), snapshot);
            HangoutRecord.add(changed.startedPoints, point.getId());
            if (HangoutData.leadsTo(previous, point.getId()))
                HangoutRecord.add(changed.finishedPoints, previous.getId());
            changed.currentPoint = point.getId();
        });
        if (previous != null && previous.getId() != point.getId())
            player.sendPacket(new PacketCoopPointUpdateNotify(pointProto(previous)));
        sendProgress(point);
    }

    /**
     * Takes the quests of chapters nobody opened out of the log; saves from before Hangout Events
     * worked can hold some. Returns true when the login must not move this quest: without a running
     * step the login would start its first one again.
     */
    public boolean skipsLoginResume(GameMainQuest quest) {
        int chapterId = HangoutData.get().chapterOfQuest(quest.getParentQuestId());
        if (chapterId == 0 || quest.isAddedByCommand()) return false;
        if (!record(chapterId).active) {
            if (!quest.getActiveQuests().isEmpty()) quest.restoreSteps(Set.of(), false);
            return true;
        }
        return quest.getActiveQuests().isEmpty();
    }

    /* Changing. */

    private void reachEnding(int chapterId, int savePoint) {
        var data = HangoutData.get();
        int ending = data.endingOf(chapterId, savePoint);
        var before = record(chapterId);
        // The client reports an ending twice, as a save point and as the end; it counts once.
        if (ending == 0 || before.currentPoint == 0) return;

        var last = GameData.getCoopPointDataMap().get(before.currentPoint);
        change(chapterId, record -> {
            record.endings.merge(savePoint, 1, Integer::sum);
            HangoutRecord.add(record.finishedPoints, record.currentPoint);
            HangoutRecord.add(record.startedPoints, ending);
            HangoutRecord.add(record.finishedPoints, ending);
            record.currentPoint = 0;
        });
        Grasscutter.getLogger()
                .debug("Hangout Event {} reached ending {}", chapterId, ending);
        if (last != null) player.sendPacket(new PacketCoopPointUpdateNotify(pointProto(last)));
        player.sendPacket(
                new PacketCoopPointUpdateNotify(
                        pointProto(GameData.getCoopPointDataMap().get(ending))));
        player.sendPacket(new PacketMainCoopUpdateNotify(mainProto(chapterId)));
        player.sendPacket(
                new PacketCoopChapterUpdateNotify(
                        chapterProto(GameData.getCoopChapterDataMap().get(chapterId))));
        player.sendPacket(new PacketCoopProgressUpdateNotify(getCurrentPoint()));
    }

    /** Ends the open run. What was seen so far stays and can be started again. */
    private void giveUp(int chapterId) {
        change(chapterId, record -> {
            record.active = false;
            record.currentPoint = 0;
            record.savePoints = new ArrayList<>();
        });
        resetQuests(chapterId, null);
        player.sendPacket(new PacketCoopProgressUpdateNotify(getCurrentPoint()));
        player.sendPacket(
                new PacketCoopChapterUpdateNotify(
                        chapterProto(GameData.getCoopChapterDataMap().get(chapterId))));
    }

    private boolean mayStart(CoopPointData point) {
        var record = record(point.getChapterId());
        if (!record.unlocked || point.getAcceptQuest() == 0) return false;
        return HangoutData.isStart(point)
                || (record.snapshots != null && record.snapshots.containsKey(point.getId()));
    }

    private boolean hasRunningStep(int chapterId) {
        return quests(chapterId).stream().anyMatch(quest -> !quest.getActiveQuests().isEmpty());
    }

    private List<GameMainQuest> quests(int chapterId) {
        return HangoutData.get().questsOf(chapterId).stream()
                .map(player.getQuestManager()::getMainQuestById)
                .filter(Objects::nonNull)
                .toList();
    }

    private HangoutRecord.Snapshot snapshot(int chapterId) {
        var record = record(chapterId);
        var snapshot = new HangoutRecord.Snapshot();
        snapshot.confidence = record.confidence;
        if (record.savePoints != null) snapshot.savePoints.addAll(record.savePoints);
        for (var quest : quests(chapterId)) {
            if (quest.isFinished()) snapshot.finishedQuests.add(quest.getParentQuestId());
            quest.getChildQuests().values().stream()
                    .filter(step -> step.getState() == QuestState.QUEST_STATE_FINISHED)
                    .forEach(step -> snapshot.finishedSteps.add(step.getSubQuestId()));
            if (!quest.isFinished())
                quest.getActiveQuests()
                        .forEach(step -> snapshot.runningSteps.add(step.getSubQuestId()));
        }
        return snapshot;
    }

    private void resetQuests(int chapterId, HangoutRecord.Snapshot snapshot) {
        Set<Integer> steps =
                snapshot == null || snapshot.finishedSteps == null
                        ? Set.of()
                        : new HashSet<>(snapshot.finishedSteps);
        Collection<Integer> finished =
                snapshot == null || snapshot.finishedQuests == null
                        ? Set.of()
                        : snapshot.finishedQuests;
        for (var quest : quests(chapterId))
            quest.restoreSteps(steps, finished.contains(quest.getParentQuestId()));
    }

    private void change(int chapterId, Consumer<HangoutRecord> change) {
        var record = record(chapterId).copy();
        change.accept(record);
        var records = new HashMap<>(player.getHangouts());
        records.put(chapterId, record);
        player.setHangouts(records);
        player.save();
    }

    private void run(Runnable action) {
        QuestManager.eventExecutor.submit(() -> {
            try {
                action.run();
            } catch (RuntimeException e) {
                Grasscutter.getLogger().error("Hangout Event request failed", e);
            }
        });
    }

    /* For the client. */

    private void sendProgress(CoopPointData point) {
        player.sendPacket(new PacketCoopPointUpdateNotify(pointProto(point)));
        player.sendPacket(new PacketCoopProgressUpdateNotify(getCurrentPoint()));
    }

    public CoopPoint pointProto(CoopPointData point) {
        var record = record(point.getChapterId());
        var state = CoopPoint.State.State_UNSTARTED;
        if (record.finishedPoints != null && record.finishedPoints.contains(point.getId()))
            state = CoopPoint.State.State_FINISHED;
        else if (record.startedPoints != null && record.startedPoints.contains(point.getId()))
            state = CoopPoint.State.State_STARTED;
        var snapshot = record.snapshots == null ? null : record.snapshots.get(point.getId());
        return CoopPoint.newBuilder()
                .setId(point.getId())
                .setState(state)
                .setSelfConfidence(
                        snapshot != null
                                ? snapshot.confidence
                                : HangoutData.get().confidenceOf(point.getChapterId()))
                .build();
    }

    /** Every chapter started so far; the client needs it again after each loading screen. */
    public List<MainCoop> startedChapters() {
        return player.getHangouts().keySet().stream()
                .filter(id -> {
                    var record = record(id).copy();
                    return record.currentPoint != 0 || !record.startedPoints.isEmpty();
                })
                .sorted()
                .map(this::mainProto)
                .toList();
    }

    MainCoop mainProto(int chapterId) {
        var record = record(chapterId).copy();
        return MainCoop.newBuilder()
                .setId(chapterId)
                .setStatus(
                        record.currentPoint != 0
                                ? MainCoop.Status.Status_RUNNING
                                : record.endings.isEmpty()
                                        ? MainCoop.Status.Status_INVALID
                                        : MainCoop.Status.Status_FINISHED)
                .setSelfConfidence(record.confidence)
                .addAllSavePointIdList(record.savePoints)
                .putAllSeenEndingMap(record.endings)
                .build();
    }

    private CoopReward.State rewardState(int chapterId, int rewardConfigId) {
        var taken = record(chapterId).takenRewards;
        if (taken != null && taken.contains(rewardConfigId)) return CoopReward.State.State_TAKEN;
        var data = GameData.getCoopRewardDataMap().get(rewardConfigId);
        return meetsAll(data.getRewardCond())
                ? CoopReward.State.State_UNLOCK
                : CoopReward.State.State_LOCK;
    }

    List<CoopReward> rewardProtos(int chapterId) {
        return GameData.getCoopRewardDataMap().values().stream()
                .filter(reward -> reward.getChapterId() == chapterId)
                .sorted(Comparator.comparingInt(reward -> reward.getId()))
                .map(reward ->
                        CoopReward.newBuilder()
                                .setId(reward.getId())
                                .setState(rewardState(chapterId, reward.getId()))
                                .build())
                .collect(Collectors.toList());
    }

    public CoopChapter chapterProto(CoopChapterData chapter) {
        int id = chapter.getId();
        var record = record(id).copy();
        var state =
                record.unlocked
                        ? CoopChapter.State.State_ACCEPT
                        : meetsAll(chapter.getUnlockCond())
                                ? CoopChapter.State.State_COND_MEET
                                : CoopChapter.State.State_COND_NOT_MEET;
        var proto =
                CoopChapter.newBuilder()
                        .setId(id)
                        .setState(state)
                        .setTotalEndCount(countEndings(id, null))
                        .setFinishedEndCount(countEndings(id, record))
                        .putAllSeenEndingMap(record.endings)
                        .addAllCoopRewardList(rewardProtos(id));
        for (var point : HangoutData.get().pointsOf(id)) proto.addCoopPointList(pointProto(point));
        GameData.getCoopCgDataMap().values().stream()
                .filter(cg -> cg.getChapterId() == id)
                .forEach(cg ->
                        proto.addCoopCgList(
                                CoopCg.newBuilder()
                                        .setId(cg.getId())
                                        .setIsUnlock(meetsAll(cg.getUnlockCond()))));
        return proto.build();
    }
}
