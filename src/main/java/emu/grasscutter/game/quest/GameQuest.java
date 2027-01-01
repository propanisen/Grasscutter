package emu.grasscutter.game.quest;

import dev.morphia.annotations.*;
import emu.grasscutter.*;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.*;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.dungeons.enums.DungeonPassConditionType;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.player.PushTipsManager;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.props.WatcherTriggerType;
import emu.grasscutter.game.quest.enums.*;
import emu.grasscutter.net.proto.ChapterStateOuterClass;
import emu.grasscutter.net.proto.QuestOuterClass.Quest;
import emu.grasscutter.scripts.data.SceneGroup;
import emu.grasscutter.server.event.player.PlayerCompleteQuestEvent;
import emu.grasscutter.server.packet.send.*;
import emu.grasscutter.utils.Utils;
import it.unimi.dsi.fastutil.ints.IntIntImmutablePair;
import java.util.*;
import javax.script.Bindings;
import lombok.*;

@Entity
public class GameQuest {
    @Transient @Getter @Setter private GameMainQuest mainQuest;
    @Transient @Getter private QuestData questData;

    @Getter private int subQuestId;
    @Getter private int mainQuestId;
    @Getter @Setter public QuestState state;

    @Getter @Setter private int startTime;
    @Getter @Setter private int acceptTime;
    @Getter @Setter private int finishTime;

    @Getter @Setter private long startGameDay;

    @Getter private int[] finishProgressList;
    @Getter private int[] failProgressList;
    @Transient @Getter private Map<String, TriggerExcelConfigData> triggerData;
    @Getter private Map<String, Boolean> triggers;
    private transient Bindings bindings;

    @Deprecated // Morphia only. Do not use.
    public GameQuest() {}

    public GameQuest(GameMainQuest mainQuest, QuestData questData) {
        this.mainQuest = mainQuest;
        this.subQuestId = questData.getId();
        this.mainQuestId = questData.getMainId();
        this.questData = questData;
        this.state = QuestState.QUEST_STATE_UNSTARTED;
        this.triggerData = new HashMap<>();
        this.triggers = new HashMap<>();
        this.finishProgressList = new int[questData.getFinishCond().size()];
        this.failProgressList = new int[questData.getFailCond().size()];
        this.finishTime = 0;
    }

    /** Whether a step that had started before is being set up again. */
    private transient boolean rewinding;
    // The start for which the signal of the marker went out, see ArrivalSteps.
    private transient long arrivalSentFor = -1;

    public void start() {
        if (!this.getMainQuest().prepareRewardIndexActions(this.questData.getBeginExec())) return;
        this.getOwner().getHangoutManager().beforeQuestStart(this);
        this.acceptTime = Utils.getCurrentSeconds();
        this.startTime = this.acceptTime;
        this.startGameDay = getOwner().getWorld().getTotalGameTimeDays();
        this.state = QuestState.QUEST_STATE_UNFINISHED;

        val triggerCond =
                questData.getFinishCond().stream()
                        .filter(p -> p.getType() == QuestContent.QUEST_CONTENT_TRIGGER_FIRE)
                        .toList();
        if (triggerCond.size() > 0) {
            for (val cond : triggerCond) {
                var newTrigger = GameData.getTriggerExcelConfigDataMap().get(cond.getParam()[0]);
                if (newTrigger != null) {
                    if (this.triggerData == null) {
                        this.triggerData = new HashMap<>();
                    }

                    triggerData.put(newTrigger.getTriggerName(), newTrigger);
                    triggers.put(newTrigger.getTriggerName(), false);
                    var group =
                            SceneGroup.of(newTrigger.getGroupId()).load(newTrigger.getSceneId());
                    this.getOwner()
                            .getWorld()
                            .getSceneById(newTrigger.getSceneId())
                            .loadTriggerFromGroup(group, newTrigger.getTriggerName(), this.getOwner());
                }
            }
        }

        this.notifyQuestListUpdate();

        // A step that runs again, at every login for instance, does not open its chapter anew.
        if (!this.rewinding && ChapterData.getBeginQuestChapterMap().containsKey(subQuestId)) {
            this.getOwner()
                    .sendPacket(
                            new PacketChapterStateNotify(
                                    ChapterData.getBeginQuestChapterMap().get(subQuestId).getId(),
                                    ChapterStateOuterClass.ChapterState.ChapterState_BEGIN));
        }

        // Some subQuests and talks become active when some other subQuests are unfinished (even
        // from
        // different MainQuests)
        this.triggerStateEvents();

        this.executeActions(this.questData.getBeginExec());
        this.getOwner().getQuestManager().checkQuestAlreadyFulfilled(this);
        MondstadtStoryQuestSupport.enableDungeonEntry(this);
        AmberFlightExamSupport.ensure(this);
        RazorWolfQuestSupport.ensure(this);
        QuestTraceLog.started(this);
        RequiredStoryChapterSupport.onQuestStarted(this);
        UnplayableQuests.onQuestStarted(this);
        StepGivings.onQuestStarted(this);
        StepTriggers.onQuestStarted(this);
        QuestRecipes.giveMissing(this);
        emu.grasscutter.game.gcg.GcgSystem.onQuestStep(this.getOwner(), this.questData);
        if (this.mainQuestId == 1012 && this.subQuestId == 101210)
            LiyuePerfumeQuestSupport.sendFormulas(getOwner());

        if (DebugConstants.LOG_QUEST_START) {
            Grasscutter.getLogger().debug("Quest {} is started", subQuestId);
        }

        this.save();
    }

    /**
     * Puts the region triggers this step waits for back into {@code scene}. They live only in
     * memory: a server restart forgets them, and a scene drops them when its last player leaves.
     * Kaeya's Story Quest step 1010001 then never saw the player enter its region. Runs whenever a
     * player enters a scene; a trigger already in place is left alone.
     */
    public void registerTriggers(emu.grasscutter.game.world.Scene scene) {
        if (scene == null
                || this.state != QuestState.QUEST_STATE_UNFINISHED
                || this.questData == null
                || this.questData.getFinishCond() == null) return;
        for (var cond : this.questData.getFinishCond()) {
            if (cond == null
                    || cond.getType() != QuestContent.QUEST_CONTENT_TRIGGER_FIRE
                    || cond.getParam() == null
                    || cond.getParam().length == 0) continue;
            var trigger = GameData.getTriggerExcelConfigDataMap().get(cond.getParam()[0]);
            if (trigger == null || trigger.getSceneId() != scene.getId()) continue;
            var name = trigger.getTriggerName();
            if (this.triggerData == null) this.triggerData = new HashMap<>();
            this.triggerData.put(name, trigger);
            if (this.triggers == null) this.triggers = new HashMap<>();
            this.triggers.putIfAbsent(name, false);
            if (Boolean.TRUE.equals(this.triggers.get(name))) continue;
            var group = SceneGroup.of(trigger.getGroupId()).load(trigger.getSceneId());
            scene.loadTriggerFromGroup(group, name);
        }
    }

    /**
     * Triggers events: 'QUEST_CONTENT_QUEST_STATE_EQUAL', 'QUEST_CONTENT_QUEST_STATE_NOT_EQUAL',
     * 'QUEST_COND_STATE_EQUAL', 'QUEST_COND_STATE_NOT_EQUAL'.
     *
     * <p>The steps already running see the change first; only then do the steps it starts begin. A
     * step started by the change must not fail on it: Sumeru step 300105 starts when 300107 has
     * finished and fails "when 300107 is finished", so the other order sent the quest back to
     * 300104 every time.
     */
    public void triggerStateEvents() {
        var questManager = this.getOwner().getQuestManager();
        var questId = this.getSubQuestId();
        var state = this.getState().getValue();

        questManager.queueEvent(
                QuestContent.QUEST_CONTENT_QUEST_STATE_EQUAL, questId, state, 0, 0, 0);
        questManager.queueEvent(
                QuestContent.QUEST_CONTENT_QUEST_STATE_NOT_EQUAL, questId, state, 0, 0, 0);
        questManager.queueEvent(QuestCond.QUEST_COND_STATE_EQUAL, questId, state, 0, 0, 0);
        questManager.queueEvent(QuestCond.QUEST_COND_STATE_NOT_EQUAL, questId, state, 0, 0, 0);
    }

    public String getTriggerNameById(int id) {
        TriggerExcelConfigData trigger = GameData.getTriggerExcelConfigDataMap().get(id);
        if (trigger != null) {
            String triggerName = trigger.getTriggerName();
            return triggerName;
        }
        // return empty string if can't find trigger
        return "";
    }

    public Player getOwner() {
        return this.getMainQuest().getOwner();
    }

    public void setConfig(QuestData config) {
        if (config == null || getSubQuestId() != config.getId()) return;
        this.questData = config;

        // An older save may have a different number of condition slots.
        // Positional flags cannot be safely mapped when the 7.1 definition changed.
        this.finishProgressList =
                reconcileProgress(this.finishProgressList, config.getFinishCond().size());
        this.failProgressList =
                reconcileProgress(this.failProgressList, config.getFailCond().size());
    }

    private static int[] reconcileProgress(int[] saved, int expectedSize) {
        if (saved != null && saved.length == expectedSize) return saved;
        return new int[expectedSize];
    }

    public void setFinishProgress(int index, int value) {
        this.finishProgressList[index] = value;
    }

    public void setFailProgress(int index, int value) {
        failProgressList[index] = value;
    }

    public boolean clearProgress(boolean notifyDelete) {
        LiyueRescuePlotRecovery.clearReportForRollback(this);
        if (getMainQuestId() == 1008 && getSubQuestId() == 100808)
            getMainQuest().setLiyueAmberSuite(0);
        // TODO improve
        var oldState = state;
        if (questData.getAcceptCond() != null && questData.getAcceptCond().size() != 0) {
            this.getMainQuest()
                    .getQuestManager()
                    .getAcceptProgressLists()
                    .put(this.getSubQuestId(), new int[questData.getAcceptCond().size()]);
        }

        if (questData.getFinishCond() != null && questData.getFinishCond().size() != 0) {
            questData.getFinishCond().forEach(this::resetConditionProgress);
            this.finishProgressList = new int[questData.getFinishCond().size()];
        }

        if (questData.getFailCond() != null && questData.getFailCond().size() != 0) {
            questData.getFailCond().forEach(this::resetConditionProgress);
            this.failProgressList = new int[questData.getFailCond().size()];
        }

        this.getMainQuest()
                .getTalks()
                .values()
                .removeIf(talk -> talk.getId() == this.getSubQuestId());

        this.getOwner().getPlayerProgress().resetCurrentProgress(String.valueOf(this.subQuestId));

        setState(QuestState.QUEST_STATE_UNSTARTED);
        finishTime = 0;
        acceptTime = 0;
        startTime = 0;

        if (oldState == QuestState.QUEST_STATE_UNSTARTED) {
            return false;
        }
        if (notifyDelete) {
            getOwner().sendPacket(new PacketDelQuestNotify(getSubQuestId()));
        }
        save();
        return true;
    }

    private void resetConditionProgress(QuestData.QuestContentCondition condition) {
        if (condition.getType() == QuestContent.QUEST_CONTENT_LUA_NOTIFY) {
            getOwner().getPlayerProgress().resetCurrentProgress(condition.getParamStr());
        } else if (condition.getType() == QuestContent.QUEST_CONTENT_ADD_QUEST_PROGRESS) {
            var params = condition.getParam();
            if (params != null && params.length > 0 && params[0] > 0) {
                getOwner().getPlayerProgress().resetCurrentProgress(String.valueOf(params[0]));
            }
        }
    }

    /** True once for every start of the step. */
    boolean firstArrivalSinceStart() {
        if (arrivalSentFor == startTime) return false;
        arrivalSentFor = startTime;
        return true;
    }

    public boolean isRetiredWithParent() {
        return state != null && state.getValue() == QuestState.QUEST_STATE_UNFINISHED.getValue()
                && mainQuest != null && mainQuest.isFinished();
    }

    public void finish() {
        finish(null, null);
    }

    /** Run skip effects only for the invocation that actually wins the completion guards. */
    public boolean finishForSkip(Runnable preflight, Runnable acceptedEffects) {
        return finish(Objects.requireNonNull(preflight), Objects.requireNonNull(acceptedEffects));
    }

    // A progress event raised by this skip cannot complete/pay the same child twice.
    private transient boolean finishing;

    private boolean finish(Runnable preflight, Runnable acceptedEffects) {
        synchronized (this) {
            if (finishing || state == QuestState.QUEST_STATE_FINISHED
                    || (acceptedEffects != null && !maySkip())) return false;
            finishing = true;
        }
        try {
            if (!allowCompletion()) return false;
            if (preflight != null) preflight.run();
            if (acceptedEffects != null && !maySkip()) return false;
            if (acceptedEffects != null && !getMainQuest().canPrepareRewardIndexActions(questData.getFinishExec())) return false;
            // Publish completion only after required server-side actions actually succeeded.
            if (acceptedEffects != null) acceptedEffects.run();
            synchronized (this) {
                if (acceptedEffects != null && !maySkip()) return false;
                if (!getMainQuest().prepareRewardIndexActions(questData.getFinishExec())) return false;
                state = QuestState.QUEST_STATE_FINISHED;
            }
            completeAcceptedQuest();
            return true;
        } finally {
            synchronized (this) { finishing = false; }
        }
    }

    private boolean maySkip() {
        return state != null && state.getValue() == QuestState.QUEST_STATE_UNFINISHED.getValue()
                && mainQuest != null && !mainQuest.isFinished();
    }

    boolean allowCompletion() {
        return new PlayerCompleteQuestEvent(this.getOwner(), this).call();
    }

    private void completeAcceptedQuest() {
        this.finishTime = Utils.getCurrentSeconds();
        AmberFlightExamSupport.stopWithQuest(this);
        RazorWolfQuestSupport.onQuestFinished(this);
        QuestDungeonReturn.onStepFinished(this);
        QuestArrival.onStepFinished(this);

        this.notifyQuestListUpdate();

        if (this.getQuestData().isFinishParent()) {
            // This quest finishes the questline - the main quest will also save the quest to db, so
            // we
            // don't have to call save() here
            this.getMainQuest().finish();
        }

        this.executeActions(this.questData.getFinishExec());
        // Some subQuests have conditions that subQuests are finished (even from different
        // MainQuests)
        this.getOwner()
                .getQuestManager()
                .queueEvent(
                        QuestContent.QUEST_CONTENT_QUEST_STATE_EQUAL,
                        this.subQuestId,
                        this.state.getValue(),
                        0,
                        0,
                        0);
        this.getOwner()
                .getQuestManager()
                .queueEvent(QuestContent.QUEST_CONTENT_FINISH_PLOT, this.subQuestId, 0);
        this.triggerStateEvents();
        this.getOwner()
                .getActivityManager()
                .triggerWatcher(
                        WatcherTriggerType.TRIGGER_FINISH_QUEST_AND,
                        String.valueOf(this.subQuestId));
        try {
            PushTipsManager.of(this.getOwner()).onQuestFinished(this.subQuestId);
        } catch (Throwable t) {
            Grasscutter.getLogger()
                    .warn("[PushTips] quest {} hook failed: {}", this.subQuestId, t.toString());
        }
        // Also covers the parent quest, which finish() above may just have completed.
        emu.grasscutter.game.achievement.AchievementStateSync.sync(this.getOwner());
        if (emu.grasscutter.game.player.Player.isAscensionStep(this.subQuestId)) {
            this.getOwner().updateWorldLevel();
        }
        this.getOwner()
                .getScene()
                .triggerDungeonEvent(
                        DungeonPassConditionType.DUNGEON_COND_FINISH_QUEST, getSubQuestId());

        this.getOwner().getProgressManager().tryUnlockOpenStates();

        if (ChapterData.getEndQuestChapterMap().containsKey(subQuestId)) {
            this.getMainQuest()
                    .getOwner()
                    .sendPacket(
                            new PacketChapterStateNotify(
                                    ChapterData.getEndQuestChapterMap().get(subQuestId).getId(),
                                    ChapterStateOuterClass.ChapterState.ChapterState_END));
        }

        // Give items for completing the quest.
        this.getQuestData()
                .getGainItems()
                .forEach(item ->
                        this.getOwner().getInventory().addItem(item, ActionReason.QuestItem));

        QuestTraceLog.finished(this);
        ArchonActStartSupport.onQuestFinished(this);
        this.getOwner().getTheaterManager().onQuestFinished(this.subQuestId);

        this.save();
        Grasscutter.getLogger().debug("Quest {} was completed.", subQuestId);
    }

    private void executeActions(List<QuestData.QuestExecParam> actions) {
        if (actions == null) return;
        for (var action : actions) {
            if (action.getType() == QuestExec.QUEST_EXEC_UPDATE_PARENT_QUEST_REWARD_INDEX) continue;
            getOwner().getServer().getQuestSystem().triggerExec(this, action, action.getParam());
        }
    }

    // TODO
    public void fail() {
        if (!this.getMainQuest().prepareRewardIndexActions(this.questData.getFailExec())) return;
        this.state = QuestState.QUEST_STATE_FAILED;
        this.finishTime = Utils.getCurrentSeconds();
        QuestTraceLog.failed(this);
        AmberFlightExamSupport.stopWithQuest(this);

        this.notifyQuestListUpdate();

        // Some subQuests have conditions that subQuests fail (even from different MainQuests)
        this.triggerStateEvents();

        this.executeActions(this.questData.getFailExec());

        if (this.getQuestData().getTrialAvatarList() != null) {
            this.getQuestData()
                    .getTrialAvatarList()
                    .forEach(t -> this.getOwner().getTeamManager().removeTrialAvatar(t));
        }

        // A failed quest must survive a disconnect before the next rewind.
        this.save();
        Grasscutter.getLogger().debug("Quest {} is failed", subQuestId);
    }

    // Return true if it did the rewind
    public boolean rewind(boolean notifyDelete) {
        getMainQuest().getChildQuests().values().stream()
                .filter(p -> p.getQuestData().getOrder() > this.getQuestData().getOrder())
                .forEach(q -> {
                    q.clearProgress(notifyDelete);
                });
        clearProgress(notifyDelete);
        this.rewinding = true;
        try {
            this.start();
        } finally {
            this.rewinding = false;
        }
        return true;
    }

    /**
     * @return A list of dungeon IDs associated with the quest's 'QUEST_CONTENT_ENTER_DUNGEON'
     *     triggers. The first element of the pair is the dungeon ID. The second element of the pair
     *     is the dungeon's scene point.
     */
    public List<IntIntImmutablePair> getDungeonIds() {
        // Check if this quest is active.
        if (this.state != QuestState.QUEST_STATE_UNFINISHED) return List.of();

        return this.getQuestData().getFinishCond().stream()
                .filter(cond -> cond.getType() == QuestContent.QUEST_CONTENT_ENTER_DUNGEON)
                .map(condition -> {
                    var params = condition.getParam();
                    // The first parameter is the ID of the dungeon.
                    // The second parameter is the dungeon entry's scene point.
                    // ex. [1, 1] = dungeon ID 1, scene point 1 or 'KaeyaDungeon'.
                    return new IntIntImmutablePair(params[0], params[1]);
                })
                .toList();
    }

    private void notifyQuestListUpdate() {
        var owner = this.getOwner();
        var questManager = owner.getQuestManager();
        if (questManager != null) {
            questManager.sendQuestUpdate(this);
        } else {
            owner.sendPacket(new PacketQuestListUpdateNotify(this));
        }
    }

    public void save() {
        getMainQuest().save();
    }

    public Quest toProto() {
        Quest.Builder proto =
                Quest.newBuilder()
                        .setQuestId(getSubQuestId())
                        .setState(getState().getValue())
                        .setParentQuestId(getMainQuestId())
                        .setStartTime(getStartTime())
                        .setStartGameTime(438)
                        .setAcceptTime(getAcceptTime());

        if (getFinishProgressList() != null) {
            for (int i : getFinishProgressList()) {
                proto.addFinishProgressList(i);
            }
        }

        if (getFailProgressList() != null) {
            for (int i : getFailProgressList()) {
                proto.addFailProgressList(i);
            }
        }

        return proto.build();
    }

    @Override
    public String toString() {
        return "Main Quest: %s; Sub Quest: %s; State: %s"
                .formatted(this.getMainQuestId(), this.getSubQuestId(), this.getState());
    }
}
