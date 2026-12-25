package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import com.mongodb.client.MongoClients;
import emu.grasscutter.GameConstants;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.config.Configuration;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.ResourceLoader;
import emu.grasscutter.data.excels.ChapterData;
import emu.grasscutter.data.excels.PersonalLineData;
import emu.grasscutter.data.excels.giving.GivingData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.database.DatabaseManager;
import emu.grasscutter.game.activity.ActivityManager;
import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.player.TeamManager;
import emu.grasscutter.game.quest.enums.LogicType;
import emu.grasscutter.game.quest.enums.QuestCond;
import emu.grasscutter.game.quest.enums.QuestContent;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.game.quest.enums.QuestType;
import emu.grasscutter.game.reward.RewardConfiguration;
import emu.grasscutter.game.systems.InventorySystem;
import emu.grasscutter.game.systems.TestPlayers;
import emu.grasscutter.game.world.Scene;
import emu.grasscutter.game.world.TestWorld;
import emu.grasscutter.game.world.World;
import emu.grasscutter.net.packet.BasePacket;
import emu.grasscutter.net.proto.ItemGivingReqOuterClass.ItemGivingReq;
import emu.grasscutter.net.proto.ItemParamOuterClass.ItemParam;
import emu.grasscutter.server.game.GameServer;
import emu.grasscutter.server.game.GameSession;
import emu.grasscutter.server.packet.recv.HandlerItemGivingReq;
import emu.grasscutter.utils.lang.Language;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Plays the story from a later chapter, like {@link StoryWalkTest} does from the prologue.
 *
 * <p>A new player is born as in {@link StoryWalkTest}; then every main quest of the chapters in
 * {@code GRASSCUTTER_STORY_FROM} is marked finished with {@link StoryChapterSeed}, the Adventure
 * Rank is set to 40 and the walk starts from there. This finds where the story stops after a given
 * point without walking all the chapters before it. Quests the skipped chapters would have given on
 * the way (map unlocks, items, characters) are missing, so a stop here can also come from the seed;
 * check such a stop in the full walk. Report in {@code build/story-walk-from.txt}. Run with:
 *
 * <pre>
 * GRASSCUTTER_STORY_FROM=1001-1306,2031 ./gradlew test -PskipHandbook=1 \
 *     --tests '*StoryWalkFromChapterTest'
 * </pre>
 *
 * <p>The walk can also be saved and resumed, so a long story does not have to be played again from
 * the start after every change. {@code GRASSCUTTER_STORY_SAVE=<name>} saves the player at the end
 * of the walk as snapshot {@code <name>} (see {@link StoryWalkSnapshot}); {@code
 * GRASSCUTTER_STORY_FROM=snapshot:<name>} loads it, as a login would, and goes on from there.
 * Resuming and saving under the same name moves the snapshot forward. {@code
 * GRASSCUTTER_STORY_FROM=prologue} walks from a new account, like {@link StoryWalkTest}, which is
 * how a first snapshot is made:
 *
 * <pre>
 * GRASSCUTTER_STORY_FROM=prologue GRASSCUTTER_STORY_SAVE=story ./gradlew test ...
 * GRASSCUTTER_STORY_FROM=snapshot:story GRASSCUTTER_STORY_SAVE=story ./gradlew test ...
 * </pre>
 */
@Tag("integration")
@EnabledIfEnvironmentVariable(named = "GRASSCUTTER_STORY_FROM", matches = ".+")
@ExtendWith(ServerResourceFixture.class)
final class StoryWalkFromChapterTest {
    private static final int PROLOGUE = 351;
    private static final int MAX_ROUNDS = 6000;

    private static final int UID = 990_000_001;

    private static String database;
    private static StoryWalkSnapshot.Meta resumed;

    @BeforeAll
    static void setUp() {
        database = "grasscutter_storywalk_" + UUID.randomUUID().toString().replace("-", "");
        Configuration.DATABASE.game.collection = database;
        Configuration.DATABASE.server.collection = database;
        var snapshot = snapshotName(System.getenv("GRASSCUTTER_STORY_FROM"));
        if (snapshot != null) resumed = StoryWalkSnapshot.restore(snapshot, database);
        Grasscutter.getConfig().server.game.enableScriptInBigWorld = true;
        Grasscutter.getConfig().server.game.gameOptions.questing.enabled = true;
        DatabaseManager.initialize();
        ResourceLoader.loadAll();
        // As at server start: reward rules need the item tables, so they load after resources.
        RewardConfiguration.load();
    }

    @AfterAll
    static void dropDatabase() {
        if (database == null) return;
        try (var client = MongoClients.create(Configuration.DATABASE.game.connectionUri)) {
            client.getDatabase(database).drop();
        }
    }

    @Test
    void playerCanWalkTheStoryFromALaterChapter() throws Exception {
        var server = TestPlayers.server();
        var questSystem = GameServer.class.getDeclaredField("questSystem");
        questSystem.setAccessible(true);
        questSystem.set(server, new QuestSystem(server));
        var inventorySystem = GameServer.class.getDeclaredField("inventorySystem");
        inventorySystem.setAccessible(true);
        inventorySystem.set(server, new InventorySystem(server));
        var player = new StoryPlayer(server, UID);
        var world = TestWorld.create(player);
        world.transferResult = true; // Teleports are recorded; there is no client to load scenes.
        // The test world is built without a server; give it the real scene registry so quests can
        // load their trigger regions into scenes.
        var scenes = World.class.getDeclaredField("scenes");
        scenes.setAccessible(true);
        scenes.set(world, new Int2ObjectOpenHashMap<Scene>());
        // Born in the open world, like a new account.
        player.setSceneId(3);
        player.setScene(world.getSceneById(3));
        var quests = player.getQuestManager();
        var errors = new ArrayList<String>();

        var fromSpec = System.getenv("GRASSCUTTER_STORY_FROM").trim();
        Set<Integer> from = Set.of();
        String startedFrom;
        if (resumed != null) {
            // Go on from a saved walk: load the player as a login does.
            StoryWalkSnapshot.load(player);
            quests.onLogin();
            drain();
            startedFrom =
                    "snapshot "
                            + resumed.name()
                            + " (saved "
                            + resumed.savedAt()
                            + " after "
                            + resumed.steps()
                            + " steps, AR "
                            + resumed.rank()
                            + ", first started from "
                            + resumed.startedFrom()
                            + ")";
        } else {
            // Pick the Traveler, as SetPlayerBornDataReq does for a new account.
            var traveler = new Avatar(GameConstants.MAIN_CHARACTER_FEMALE);
            player.addAvatar(traveler, false);
            player.setMainCharacterId(traveler.getAvatarId());
            var team = player.getTeamManager().getCurrentSinglePlayerTeamInfo().getAvatars();
            team.clear();
            team.add(traveler.getAvatarId());

            quests.onPlayerBorn();
            drain();
            assertNotNull(quests.getMainQuestById(PROLOGUE), "the prologue does not start");
            if (!fromSpec.equalsIgnoreCase("prologue")) {
                from = StoryChapterSeed.parseChapters(fromSpec);
                assertFalse(from.isEmpty(), "GRASSCUTTER_STORY_FROM names no chapter");
            }
            startedFrom = from.isEmpty() ? "the prologue" : "chapters " + fromSpec;
        }

        // The main quests of the chapters in GRASSCUTTER_STORY_FROM are marked finished first,
        // as on a test account.
        if (!from.isEmpty()) {
            quests.getMainQuestById(PROLOGUE).markFinishedQuietly(0);
            StoryChapterSeed.finishChapters(player, from);
            player.setLevel(40);
            ArchonActStartSupport.check(quests);
            drain();
        }

        // Every finished step in the order it finished and how, over all walks of a snapshot.
        var journal =
                resumed == null
                        ? new LinkedHashMap<Integer, String>()
                        : StoryWalkSnapshot.journal(resumed.name());
        var skipped = new TreeMap<Integer, String>();
        record(quests, journal, skipped, from.isEmpty() ? "done" : "seeded");

        var finishedOrder = new ArrayList<Integer>();
        var finished = new HashSet<Integer>();
        var stuck = new TreeMap<Integer, String>();
        var tried = new HashSet<Integer>();
        var rankUps = new ArrayList<String>();
        var storyKeys = new ArrayList<String>();
        var startTalks = new ArrayList<String>();
        var triedTalks = new HashSet<Integer>();
        var handIns = new ArrayList<String>();
        var triedGivings = new HashSet<Integer>();
        var unfinishable = new TreeMap<Integer, String>();
        String endReason = "the walk ran out of rounds";
        for (int round = 0; round < MAX_ROUNDS; round++) {
            record(quests, journal, skipped, "done");
            var waiting = waitingSteps(quests);
            // Some steps are started with a delay; give them time before skipping or stopping.
            for (int wait = 0;
                    wait < 50 && waiting.stream().allMatch(q -> tried.contains(q.getSubQuestId()));
                    wait++) {
                Thread.sleep(100);
                drain();
                waiting = waitingSteps(quests);
            }
            if (waiting.isEmpty()) {
                endReason = "no step is waiting any more";
                break;
            }

            var untried =
                    waiting.stream().filter(q -> !tried.contains(q.getSubQuestId())).findFirst();
            if (untried.isPresent()) {
                var step = untried.get();
                for (var cond : step.getQuestData().getFinishCond()) {
                    // A player does one of the things that finish a step, not all of them; the
                    // next step may fail on the others (7219905 fails on the second talk of
                    // 7219901).
                    if (step.getState() == QuestState.QUEST_STATE_FINISHED) break;
                    try {
                        actLikeTheClient(step, cond);
                        quests.triggerEvent(
                                (QuestContent) cond.getType(),
                                Objects.requireNonNullElse(cond.getParamStr(), ""),
                                cond.getParam());
                    } catch (RuntimeException e) {
                        errors.add(step.getSubQuestId() + " " + cond.getType() + ": " + e);
                    }
                }
                drain();
                if (step.getState() == QuestState.QUEST_STATE_FINISHED) {
                    if (finished.add(step.getSubQuestId())) finishedOrder.add(step.getSubQuestId());
                } else {
                    tried.add(step.getSubQuestId());
                }
                continue;
            }

            // A quest may wait for the player to hand something over and pick what, e.g. one of
            // two dishes; the next step depends on the pick. Hand over the first choice through
            // the server's own check, as a player picking the first answer.
            var giving = nextGroupGiving(player, triedGivings);
            if (giving != null) {
                triedGivings.add(giving.getId());
                int groupId = giving.getGivingGroupIds().get(0);
                int itemId = GameData.getGivingGroupDataMap().get(groupId).getItemIds().get(0);
                int count = Math.max(1, giving.getGivingGroupCount());
                player.getInventory().addItem(itemId, count);
                var request =
                        ItemGivingReq.newBuilder()
                                .setGivingId(giving.getId())
                                .addItemParamList(
                                        ItemParam.newBuilder().setItemId(itemId).setCount(count))
                                .build();
                boolean given =
                        quests.tryCompleteGroupItemGiving(
                                giving.getId(),
                                () ->
                                        HandlerItemGivingReq.submitGroupItems(
                                                player.getInventory(), giving, request));
                drain();
                handIns.add(
                        giving.getId()
                                + ": "
                                + count
                                + " x "
                                + itemId
                                + " of group "
                                + groupId
                                + (given ? "" : ", refused"));
                continue;
            }

            // A story quest may be waiting for a higher Adventure Rank. A player gets there by
            // exploring; do the same, but only to the rank that quest asks for.
            int rank = nextStoryRank(player);
            if (rank > 0) {
                rankUps.add(
                        "AR "
                                + player.getLevel()
                                + " -> "
                                + rank
                                + " after "
                                + finishedOrder.size()
                                + " steps");
                player.setLevel(rank);
                drain();
                continue;
            }

            // A quest may start when the player talks to someone, e.g. the Chasm quest 71042.
            // Talk to them once everything else the quest asks for holds, as a player who walks
            // up to the NPC.
            var talk = nextStartTalk(player, triedTalks);
            if (talk != null) {
                triedTalks.add(talk[1]);
                quests.triggerEvent(QuestCond.QUEST_COND_COMPLETE_TALK, "", talk[1], 0);
                drain();
                startTalks.add(
                        "talk " + talk[1] + " for " + talk[0] + " after " + finishedOrder.size());
                continue;
            }

            // A Story Quest waits for the player to spend a Story Key on it. Do that once the
            // quests it asks for are finished, as a player who has keys would.
            var line = nextPersonalLine(player);
            if (line != null) {
                storyKeys.add(
                        "line "
                                + line.getId()
                                + " (starts "
                                + line.getStartQuestId()
                                + ") after "
                                + finishedOrder.size()
                                + " steps");
                StoryQuestLines.open(player, line);
                drain();
                continue;
            }

            // Nothing a player could do moves the story on. The step left needs something the
            // walk cannot do without a scene, e.g. a fight: finish it the way the `quest finish`
            // command does and note it, so the walk can go on. Failure branches and steps that
            // wait for other quests are never forced.
            var forced =
                    waiting.stream()
                            .filter(StoryWalkFromChapterTest::isPlayerStep)
                            .filter(q -> !unfinishable.containsKey(q.getSubQuestId()))
                            .findFirst();
            if (forced.isEmpty()) {
                endReason = "only steps that wait for other quests or for a failure are left";
                break;
            }
            var step = forced.get();
            skipped.put(step.getSubQuestId(), describe(step));
            step.finish();
            drain();
            if (step.getState() != QuestState.QUEST_STATE_FINISHED) {
                // Note it and go on with the other quests; one stuck side quest must not end the
                // walk through the story.
                skipped.remove(step.getSubQuestId());
                unfinishable.put(step.getSubQuestId(), describe(step));
                continue;
            }
            if (finished.add(step.getSubQuestId())) finishedOrder.add(step.getSubQuestId());
        }

        record(quests, journal, skipped, "done");
        for (var step : waitingSteps(quests)) stuck.put(step.getSubQuestId(), describe(step));
        writeJournal(quests, journal, stuck, unfinishable, startedFrom, player.getLevel());

        var report = new StringBuilder();
        report.append("Walk started from ").append(startedFrom).append('\n');
        var mains = new TreeMap<Integer, GameMainQuest>(quests.getMainQuests());
        report.append("Main quests started: ").append(mains.size()).append('\n');
        mains.forEach((id, main) ->
                report.append("  ")
                        .append(id)
                        .append(title(id))
                        .append(": ")
                        .append(main.isFinished() ? "finished" : main.getState())
                        .append(childStates(main))
                        .append('\n'));
        report.append("Adventure Rank at the end: ").append(player.getLevel()).append('\n');
        report.append("Rank raised by exploring: ").append(rankUps.size()).append('\n');
        rankUps.forEach(r -> report.append("  ").append(r).append('\n'));
        report.append("Quests started by talking to someone: ")
                .append(startTalks.size())
                .append('\n');
        startTalks.forEach(t -> report.append("  ").append(t).append('\n'));
        report.append("Story Quests unlocked with a key: ").append(storyKeys.size()).append('\n');
        storyKeys.forEach(k -> report.append("  ").append(k).append('\n'));
        report.append("Items handed over: ").append(handIns.size()).append('\n');
        handIns.forEach(h -> report.append("  ").append(h).append('\n'));
        report.append("Steps finished in order: ").append(finishedOrder.size()).append('\n');
        finishedOrder.forEach(id -> report.append("  ").append(id).append('\n'));
        report.append("Steps skipped because they need the scene: ")
                .append(skipped.size())
                .append('\n');
        skipped.forEach(
                (id, why) -> report.append("  ").append(id).append(' ').append(why).append('\n'));
        report.append("Steps that cannot be finished even by command: ")
                .append(unfinishable.size())
                .append('\n');
        unfinishable.forEach(
                (id, why) -> report.append("  ").append(id).append(' ').append(why).append('\n'));
        report.append("Steps still waiting: ").append(stuck.size()).append('\n');
        stuck.forEach(
                (id, why) -> report.append("  ").append(id).append(' ').append(why).append('\n'));
        report.append("Walk ended: ").append(endReason).append('\n');
        report.append("Errors: ").append(errors.size()).append('\n');
        errors.forEach(e -> report.append("  ").append(e).append('\n'));
        var file = Path.of("build", "story-walk-from.txt").toAbsolutePath();
        Files.createDirectories(file.getParent());
        Files.writeString(file, report);
        System.out.println(report);
        System.out.println("Report written to " + file);

        var save = System.getenv("GRASSCUTTER_STORY_SAVE");
        if (save != null && !save.isBlank()) {
            var meta =
                    new StoryWalkSnapshot.Meta(
                            save.trim(),
                            java.time.LocalDateTime.now().withNano(0).toString(),
                            resumed == null ? startedFrom : resumed.startedFrom(),
                            journal.size(),
                            player.getLevel());
            StoryWalkSnapshot.save(player, database, meta, journal);
            System.out.println(
                    "Snapshot "
                            + meta.name()
                            + " saved: "
                            + meta.steps()
                            + " steps in all, AR "
                            + meta.rank());
        }

        assertTrue(
                errors.isEmpty(),
                "reporting a player action failed, see build/story-walk-from.txt");
    }

    /**
     * Adds the steps that finished since the last call to the journal: {@code seeded} for steps the
     * chapter seed marked finished, {@code forced} for steps the walk finished like the {@code
     * quest finish} command, {@code unplayable} for steps the server skipped because their scene
     * scripts are missing, and {@code done} for the rest. Steps that finished together are listed
     * by finish time, then id.
     */
    static void record(
            QuestManager quests,
            Map<Integer, String> journal,
            Map<Integer, String> forced,
            String how) {
        var fresh = new ArrayList<GameQuest>();
        for (var main : quests.getMainQuests().values()) {
            for (var step : main.getChildQuests().values()) {
                if (step.getState() == QuestState.QUEST_STATE_FINISHED
                        && !journal.containsKey(step.getSubQuestId())) fresh.add(step);
            }
        }
        fresh.sort(
                Comparator.comparingInt(GameQuest::getFinishTime)
                        .thenComparingInt(GameQuest::getSubQuestId));
        for (var step : fresh) {
            int id = step.getSubQuestId();
            String kind;
            if (forced.containsKey(id)) kind = "forced";
            else if (!how.equals("seeded") && UnplayableQuests.get().reason(id) != null)
                kind = "unplayable";
            else kind = how;
            journal.put(id, kind);
        }
    }

    /**
     * Writes {@code build/story-walk-from.json} for {@code tools/storywalk-md.py}: the journal, the
     * state of every step of every started main quest, and the steps still waiting.
     */
    private static void writeJournal(
            QuestManager quests,
            Map<Integer, String> journal,
            Map<Integer, String> waiting,
            Map<Integer, String> unfinishable,
            String startedFrom,
            int rank)
            throws java.io.IOException {
        var steps = new ArrayList<Map<String, Object>>();
        journal.forEach((id, how) -> steps.add(Map.of("sub", id, "how", how)));
        var states = new TreeMap<Integer, Map<Integer, Integer>>();
        quests.getMainQuests()
                .forEach((id, main) -> {
                    var children = new TreeMap<Integer, Integer>();
                    main.getChildQuests()
                            .forEach((sub, step) -> children.put(sub, step.getState().getValue()));
                    states.put(id, children);
                });
        var out = new LinkedHashMap<String, Object>();
        out.put("savedAt", java.time.LocalDateTime.now().withNano(0).toString());
        out.put("startedFrom", resumed == null ? startedFrom : resumed.startedFrom());
        out.put("rank", rank);
        out.put("steps", steps);
        out.put("states", states);
        out.put(
                "finishedMains",
                quests.getMainQuests().values().stream()
                        .filter(GameMainQuest::isFinished)
                        .map(GameMainQuest::getParentQuestId)
                        .sorted()
                        .toList());
        out.put("waiting", waiting);
        out.put("unfinishable", unfinishable);
        var file = Path.of("build", "story-walk-from.json").toAbsolutePath();
        Files.writeString(file, emu.grasscutter.utils.JsonUtils.encode(out));
    }

    /** The snapshot named by {@code snapshot:<name>}, or {@code null} for any other start. */
    static String snapshotName(String from) {
        if (from == null) return null;
        from = from.trim();
        return from.startsWith("snapshot:") ? from.substring("snapshot:".length()).trim() : null;
    }

    /**
     * A logged-in player without a client. Managers that the login normally creates are created
     * here; packets go nowhere.
     */
    static final class StoryPlayer extends Player {
        StoryPlayer(GameServer server, int uid) throws ReflectiveOperationException {
            setUid(uid);
            setNickname("StoryWalk");
            setSession(new GameSession(server));
            setSceneLoadState(SceneLoadState.LOADED);
            setField("teamManager", new TeamManager(this));
            server.getPlayers().put(uid, this);
            loadBattlePassManager();
            setField("activityManager", new ActivityManager(this));
        }

        private void setField(String name, Object value) throws ReflectiveOperationException {
            var field = Player.class.getDeclaredField(name);
            field.setAccessible(true);
            field.set(this, value);
        }

        @Override
        public void sendPacket(BasePacket packet) {}

        @Override
        public boolean isOnline() {
            return true;
        }
    }

    /** Sets up the state that the player's action leaves behind before it is reported. */
    private static void actLikeTheClient(GameQuest step, QuestData.QuestContentCondition cond) {
        var player = step.getOwner();
        int[] param = cond.getParam();
        switch ((QuestContent) cond.getType()) {
            // The player walked into the quest's region.
            case QUEST_CONTENT_TRIGGER_FIRE ->
                    step.getTriggers().put(step.getTriggerNameById(param[0]), true);
            // The player touched the Teleport Waypoint.
            case QUEST_CONTENT_UNLOCK_TRANS_POINT ->
                    player.getUnlockedScenePoints(param[0]).add(param[1]);
            // The scene script reported its part, e.g. a puzzle or fight is done.
            case QUEST_CONTENT_LUA_NOTIFY ->
                    player.getPlayerProgress()
                            .addToCurrentProgress(cond.getParamStr(), Math.max(1, cond.getCount()));
            // The player picked the item up.
            case QUEST_CONTENT_OBTAIN_ITEM ->
                    player.getInventory().addItem(param[0], Math.max(1, cond.getCount()));
            // The player cleared the domain.
            case QUEST_CONTENT_FINISH_DUNGEON ->
                    player.getPlayerProgress().getCompletedDungeons().add(param[0]);
            // The player waited, e.g. at a clock, until the required hour.
            case QUEST_CONTENT_GAME_TIME_TICK -> {
                var world = player.getWorld();
                int fromHour = Integer.parseInt(cond.getParamStr().split(",")[0].trim());
                long day = world.getTotalGameTimeDays() + param[0] + 1;
                world.changeTime((day * 1440 + fromHour * 60L + 30) * 1000);
            }
            default -> {}
        }
    }

    /** An active hand-in where the player picks from groups, not yet tried by the walk. */
    private static GivingData nextGroupGiving(Player player, Set<Integer> tried) {
        for (var record : player.getPlayerProgress().getItemGivings().values()) {
            var data = GameData.getGivingDataMap().get(record.getGivingId());
            if (record.isFinished()
                    || tried.contains(record.getGivingId())
                    || data == null
                    || data.getGivingMethod() != GivingData.GiveMethod.GIVING_METHOD_VAGUE_GROUP
                    || data.getGivingGroupIds() == null
                    || data.getGivingGroupIds().isEmpty()) continue;
            var group = GameData.getGivingGroupDataMap().get((int) data.getGivingGroupIds().get(0));
            if (group == null || group.getItemIds() == null || group.getItemIds().isEmpty())
                continue;
            return data;
        }
        return null;
    }

    /** A copy of the main quests; a quest action may still add one while they are read. */
    private static List<GameMainQuest> mainQuests(QuestManager quests) {
        for (int attempt = 0; ; attempt++) {
            try {
                return new ArrayList<>(quests.getMainQuests().values());
            } catch (RuntimeException e) {
                if (attempt == 100) throw e;
                Thread.onSpinWait();
            }
        }
    }

    private static List<GameQuest> waitingSteps(QuestManager quests) {
        var waiting = new ArrayList<GameQuest>();
        for (var main : mainQuests(quests)) {
            // Optional branches of a finished main quest are left open in the game too.
            if (main.isFinished()) continue;
            for (var quest : new ArrayList<>(main.getChildQuests().values())) {
                if (quest.getState() == QuestState.QUEST_STATE_UNFINISHED
                        && quest.getQuestData() != null
                        && !quest.getQuestData().getFinishCond().isEmpty()) waiting.add(quest);
            }
        }
        waiting.sort(
                Comparator.comparingInt((GameQuest q) -> q.getMainQuestId())
                        .thenComparingInt(q -> q.getQuestData().getOrder()));
        return waiting;
    }

    /**
     * The lowest Adventure Rank above the player's that an Archon or Story Quest step is waiting
     * for, where every other start condition of that step already holds; 0 if there is none.
     */
    /**
     * A quest step that starts on a talk while everything else it asks for already holds: the step
     * and the talk, or null.
     */
    private static int[] nextStartTalk(Player player, Set<Integer> tried) {
        var quests = player.getQuestManager();
        var system = player.getServer().getQuestSystem();
        for (var data : GameData.getQuestDataMap().values()) {
            var conditions = data.getAcceptCond();
            if (conditions == null || conditions.isEmpty() || quests.wasSubQuestStarted(data))
                continue;
            int talkId = 0;
            var progress = new int[conditions.size()];
            for (int i = 0; i < conditions.size(); i++) {
                var cond = conditions.get(i);
                if (cond.getType() == QuestCond.QUEST_COND_COMPLETE_TALK) {
                    talkId = cond.getParam()[0];
                    progress[i] = 1;
                } else if (cond.getType() != null && holds(system, player, data, cond)) {
                    progress[i] = 1;
                }
            }
            if (talkId <= 0 || tried.contains(talkId)) continue;
            var withoutTalk = progress.clone();
            for (int i = 0; i < conditions.size(); i++)
                if (conditions.get(i).getType() == QuestCond.QUEST_COND_COMPLETE_TALK)
                    withoutTalk[i] = 0;
            // The talk must be what is missing, not something else.
            if (LogicType.calculate(data.getAcceptCondComb(), progress)
                    && !LogicType.calculate(data.getAcceptCondComb(), withoutTalk))
                return new int[] {data.getSubId(), talkId};
        }
        return null;
    }

    /** Some conditions only make sense with an event, e.g. a Lua notice; they do not hold. */
    private static boolean holds(
            QuestSystem system,
            Player player,
            QuestData data,
            QuestData.QuestAcceptCondition cond) {
        try {
            return system.triggerCondition(player, data, cond, "", cond.getParam());
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** A Story Quest line the player could unlock now: all quests it asks for are finished. */
    private static PersonalLineData nextPersonalLine(Player player) {
        var quests = player.getQuestManager();
        return GameData.getPersonalLineDataMap().values().stream()
                .filter(line -> !player.getPersonalLineList().contains(line.getId()))
                .filter(line ->
                        line.getPreQuestId() != null
                                && StoryQuestLines.missingQuest(quests, line) == 0)
                .min(java.util.Comparator.comparingInt(PersonalLineData::getId))
                .orElse(null);
    }

    private static int nextStoryRank(Player player) {
        var quests = player.getQuestManager();
        var system = player.getServer().getQuestSystem();
        int best = 0;
        for (var data : GameData.getQuestDataMap().values()) {
            var main = GameData.getMainQuestDataMap().get(data.getMainId());
            if (main == null
                    || (main.getType() != null && main.getType() != QuestType.LQ)
                    || quests.wasSubQuestStarted(data)
                    || data.getAcceptCond() == null) continue;
            // A chapter can also ask for a rank, e.g. AR 30 for Inazuma.
            int needed = chapterRank(data.getMainId());
            boolean othersHold = true;
            for (var cond : data.getAcceptCond()) {
                if (cond.getType() == QuestCond.QUEST_COND_PLAYER_LEVEL_EQUAL_GREATER) {
                    needed = Math.max(needed, cond.getParam()[0]);
                } else if (!system.triggerCondition(player, data, cond, "", cond.getParam())) {
                    othersHold = false;
                }
            }
            if (othersHold
                    && data.getAcceptCondComb() != LogicType.LOGIC_OR
                    && needed > player.getLevel()
                    && (best == 0 || needed < best)) best = needed;
        }
        return best;
    }

    /** The Adventure Rank the chapter of a main quest asks for, or 0. */
    private static int chapterRank(int mainQuestId) {
        for (var chapter : ChapterData.getBeginQuestChapterMap().values()) {
            var begin = GameData.getQuestDataMap().get(chapter.getBeginQuestId());
            if (begin != null && begin.getMainId() == mainQuestId) {
                return chapter.getNeedPlayerLevel();
            }
        }
        return 0;
    }

    /** The English title, or nothing for quests without one (prologue parts, test rows). */
    private static String title(int mainQuestId) {
        var data = GameData.getMainQuestDataMap().get(mainQuestId);
        if (data == null || data.getTitleTextMapHash() == 0) return "";
        try {
            var text = Language.getTextMapKey(data.getTitleTextMapHash()).get("EN");
            if (text == null || text.isBlank() || text.startsWith("[")) return "";
            return " " + text;
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static String childStates(GameMainQuest main) {
        var states = new StringJoiner(", ", " [", "]");
        new TreeMap<>(main.getChildQuests())
                .forEach((id, quest) -> states.add(id + "=" + quest.getState().getValue()));
        return states.toString();
    }

    /**
     * Whether finishing the step is up to the player. Failure branches (losing a domain) and steps
     * that only wait for other quests are not.
     */
    private static boolean isPlayerStep(GameQuest step) {
        return step.getQuestData().getFinishCond().stream()
                .noneMatch(c ->
                        switch ((QuestContent) c.getType()) {
                            case QUEST_CONTENT_FAIL_DUNGEON,
                                    QUEST_CONTENT_TEAM_DEAD,
                                    QUEST_CONTENT_QUEST_STATE_EQUAL,
                                    QUEST_CONTENT_QUEST_STATE_NOT_EQUAL,
                                    QUEST_CONTENT_PARENT_QUEST_STATE_EQUAL ->
                                    true;
                            default -> false;
                        });
    }

    private static String describe(GameQuest step) {
        var conds = new StringJoiner(", ");
        for (var cond : step.getQuestData().getFinishCond()) {
            var paramStr = cond.getParamStr();
            conds.add(
                    cond.getType()
                            + Arrays.toString(cond.getParam())
                            + (paramStr == null || paramStr.isEmpty()
                                    ? ""
                                    : " \"" + paramStr + "\""));
        }
        return "waits for " + conds;
    }

    /**
     * Quest hand-offs and actions run on the quest event thread and queue more work there; wait
     * until it has nothing left to do.
     */
    private static void drain() throws Exception {
        var pool = (ThreadPoolExecutor) QuestManager.eventExecutor;
        do {
            pool.submit(() -> {}).get(30, TimeUnit.SECONDS);
        } while (!pool.getQueue().isEmpty());
    }
}
