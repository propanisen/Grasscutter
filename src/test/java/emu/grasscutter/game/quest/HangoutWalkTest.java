package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import com.mongodb.client.MongoClients;
import emu.grasscutter.GameConstants;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.config.Configuration;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.ResourceLoader;
import emu.grasscutter.data.excels.CoopPointData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.database.DatabaseManager;
import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.hangout.HangoutData;
import emu.grasscutter.game.quest.enums.QuestCond;
import emu.grasscutter.game.quest.enums.QuestContent;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.game.reward.RewardConfiguration;
import emu.grasscutter.game.systems.InventorySystem;
import emu.grasscutter.game.systems.TestPlayers;
import emu.grasscutter.game.world.Scene;
import emu.grasscutter.game.world.TestWorld;
import emu.grasscutter.game.world.World;
import emu.grasscutter.net.proto.CoopChapterOuterClass.CoopChapter;
import emu.grasscutter.net.proto.CoopPointOuterClass.CoopPoint;
import emu.grasscutter.net.proto.MainCoopOuterClass.MainCoop;
import emu.grasscutter.net.proto.CoopRewardOuterClass.CoopReward;
import emu.grasscutter.server.game.GameServer;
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
 * Plays every Hangout Event without a game client, over and over with other choices, until each
 * ending was seen. A running step is finished through one of its own finish conditions, as in
 * {@link StoryWalkTest}; save points go through the same call the client's report does. The report
 * is {@code build/hangout-walk.txt}. It does not check the client's side: which choices are offered
 * and which save points a talk reports. Run like the story walk, with {@code '*HangoutWalkTest'}.
 */
@Tag("integration")
@EnabledIfEnvironmentVariable(named = "GRASSCUTTER_STORY_TEST", matches = "1")
@ExtendWith(ServerResourceFixture.class)
final class HangoutWalkTest {
    private static final int RUNS = 400;
    private static final int STEPS = 150;
    private static final int STORY_KEY = 107;

    private static String database;

    private final Random random = new Random(7);
    private final StringBuilder report = new StringBuilder();
    private StoryWalkTest.StoryPlayer player;

    @BeforeAll
    static void setUp() {
        database = "grasscutter_hangout_" + UUID.randomUUID().toString().replace("-", "");
        Configuration.DATABASE.game.collection = database;
        Configuration.DATABASE.server.collection = database;
        Grasscutter.getConfig().server.game.enableScriptInBigWorld = true;
        Grasscutter.getConfig().server.game.gameOptions.questing.enabled = true;
        // The test counts the keys.
        Grasscutter.getConfig().server.game.gameOptions.storyKeys = 0;
        DatabaseManager.initialize();
        ResourceLoader.loadAll();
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
    void everyEndingCanBeReached() throws Exception {
        var server = TestPlayers.server();
        set(GameServer.class, server, "questSystem", new QuestSystem(server));
        set(GameServer.class, server, "inventorySystem", new InventorySystem(server));
        player = new StoryWalkTest.StoryPlayer(server, 990_000_002);
        var world = TestWorld.create(player);
        world.transferResult = true;
        set(World.class, world, "scenes", new Int2ObjectOpenHashMap<Scene>());
        player.setSceneId(3);
        player.setScene(world.getSceneById(3));
        var traveler = new Avatar(GameConstants.MAIN_CHARACTER_FEMALE);
        player.addAvatar(traveler, false);
        player.setMainCharacterId(traveler.getAvatarId());
        var team = player.getTeamManager().getCurrentSinglePlayerTeamInfo().getAvatars();
        team.clear();
        team.add(traveler.getAvatarId());

        var hangouts = player.getHangoutManager();
        var problems = new ArrayList<String>();
        for (int id : new TreeSet<>(GameData.getCoopChapterDataMap().keySet())) {
            // Set GRASSCUTTER_HANGOUTS=101401,102401 to play only these.
            var only = System.getenv("GRASSCUTTER_HANGOUTS");
            if (only != null && !only.contains(String.valueOf(id))) continue;
            hangouts.unlockChapter(id);
            drain();
            if (id != 103402) // Follows on 103401; its own requirements may be met by then.
                assertNotEquals(CoopChapter.State.State_ACCEPT, chapter(id).getState());
            meetRequirements(id);
            hangouts.unlockChapter(id);
            drain();
            assertNotEquals(
                    CoopChapter.State.State_ACCEPT, chapter(id).getState(), "opened without a key");
            player.getInventory().addItem(STORY_KEY, 2);
            hangouts.unlockChapter(id);
            drain();
            if (chapter(id).getState() != CoopChapter.State.State_ACCEPT) {
                problems.add("cannot unlock " + requirements(id));
                write(problems);
                player.getInventory().payItem(STORY_KEY, 2);
                continue;
            }
            assertEquals(0, player.getInventory().getItemCountById(STORY_KEY));

            var missing = walkChapter(id);
            if (!missing.isEmpty()) problems.add(id + " never reached " + missing);
            if (!checkRewards(id)) problems.add(id + " gives wrong rewards");
            replayPoints(id, problems);
            write(problems);
        }
        assertTrue(problems.isEmpty(), problems.toString());
    }

    private void write(List<String> problems) throws Exception {
        var file = Path.of("build", "hangout-walk.txt").toAbsolutePath();
        Files.createDirectories(file.getParent());
        Files.writeString(file, report + "Problems:\n  " + String.join("\n  ", problems) + "\n");
    }

    private Set<Integer> walkChapter(int id) throws Exception {
        var hangouts = player.getHangoutManager();
        var points = points(id);
        int start = points.stream().filter(p -> p.getType().equals("POINT_START")).findFirst().orElseThrow().getId();
        var endings = new TreeSet<Integer>();
        points.stream().filter(p -> p.getType().equals("POINT_END")).forEach(p -> endings.add(p.getId()));
        int total = endings.size();
        var stuck = new TreeMap<String, Integer>();
        int run = 0;
        for (; run < RUNS && !endings.isEmpty(); run++) {
            // From the start, or from any point seen before, like the player's chart.
            var states = chapter(id).getCoopPointListList();
            var seen = states.stream()
                    .filter(p -> p.getState() != CoopPoint.State.State_UNSTARTED && !endings.contains(p.getId()))
                    .map(CoopPoint::getId)
                    .filter(p -> !type(p).equals("POINT_END"))
                    .toList();
            int from = seen.isEmpty() || random.nextInt(3) == 0 ? start : seen.get(random.nextInt(seen.size()));
            hangouts.startPoint(from);
            drain();
            assertNotEquals(0, hangouts.getCurrentPoint(), "point " + from + " does not start");
            int before = hangouts.getCurrentPoint();
            String end = play(id, endings);
            if (end != null) stuck.merge(end, 1, Integer::sum);
            if (hangouts.getCurrentPoint() != 0 && random.nextBoolean()) {
                hangouts.cancelChapter(id);
                drain();
                assertEquals(0, hangouts.getCurrentPoint());
                assertTrue(running(id).isEmpty(), "steps left after giving up " + id + " from " + before);
            }
        }
        report.append(id).append(": ").append(total - endings.size()).append(" of ").append(total)
                .append(" endings in ").append(run).append(" runs\n");
        stuck.entrySet().stream().limit(4).forEach(e -> { String where = e.getKey(); int times = e.getValue(); report.append("  ").append(times).append("x stopped: ").append(where).append('\n'); });
        return endings;
    }

    /** Plays on until an ending; returns where it stopped, or null at an ending. */
    private String play(int id, Set<Integer> endings) throws Exception {
        var quests = player.getQuestManager();
        var hangouts = player.getHangoutManager();
        var trace = new ArrayDeque<String>();
        trace.add("from " + hangouts.getCurrentPoint());
        for (int i = 0; i < STEPS; i++) {
            var running = running(id);
            if (hangouts.getCurrentPoint() == 0) {
                chapter(id).getCoopPointListList().stream()
                        .filter(p -> p.getState() == CoopPoint.State.State_FINISHED)
                        .forEach(p -> endings.remove(p.getId()));
                return null;
            }
            // What the client gets after a loading screen or a new login.
            var sent = hangouts.startedChapters().stream().filter(c -> c.getId() == id).toList();
            assertEquals(1, sent.size(), id + " is not sent again");
            assertEquals(MainCoop.Status.Status_RUNNING, sent.get(0).getStatus(), id + " is not sent as running");
            var choices = new ArrayList<Map.Entry<GameQuest, QuestData.QuestContentCondition>>();
            for (var step : running)
                for (var cond : step.getQuestData().getFinishCond())
                    if (cond.getType() != null && playable((QuestContent) cond.getType()))
                        choices.add(Map.entry(step, cond));
            if (choices.isEmpty()) {
                var where = new StringJoiner("; ");
                where.add("at point " + hangouts.getCurrentPoint());
                running.forEach(s -> where.add(s.getSubQuestId() + " " + StoryWalkTest.describe(s)));
                return where + "\n      " + trace + "\n      " + states(id);
            }
            // Rather go on than end at an ending seen before.
            var fresh = choices.stream().filter(c -> !seenEnding(id, c.getValue(), endings)).toList();
            if (!fresh.isEmpty()) choices.retainAll(fresh);
            var choice = choices.get(random.nextInt(choices.size()));
            var cond = choice.getValue();
            int[] param = cond.getParam();
            trace.add(choice.getKey().getSubQuestId() + ":" + cond.getType().toString().substring(14) + Arrays.toString(param));
            if (trace.size() > 12) trace.removeFirst();
            switch ((QuestContent) cond.getType()) {
                case QUEST_CONTENT_MAIN_COOP_ENTER_SAVE_POINT -> hangouts.saveProgress(param[0], param[1], 5);
                case QUEST_CONTENT_MAIN_COOP_ENTER_ANY_SAVE_POINT -> hangouts.saveProgress(param[0], anySavePoint(id, choice.getKey()), 5);
                case QUEST_CONTENT_FINISH_ITEM_GIVING -> {
                    // The dish or gift the player picks decides how it goes on.
                    var groups = new ArrayList<>(List.of(0));
                    for (var data : GameData.getQuestDataMap().values())
                        for (var accept : data.getAcceptCond())
                            if (accept.getType() == QuestCond.QUEST_COND_ITEM_GIVING_FINISHED && accept.getParam()[0] == param[0])
                                groups.add(accept.getParam()[1]);
                    int group = groups.get(groups.size() == 1 ? 0 : 1 + random.nextInt(groups.size() - 1));
                    player.getQuestManager().queueEvent(QuestContent.QUEST_CONTENT_FINISH_ITEM_GIVING, param[0], group);
                    player.getQuestManager().queueEvent(QuestCond.QUEST_COND_ITEM_GIVING_FINISHED, param[0], group);
                }
                default -> {
                    StoryWalkTest.actLikeTheClient(choice.getKey(), cond);
                    drain();
                    // The scene's part (fights, regions, items) is not simulated.
                    if (choice.getKey().getState() == QuestState.QUEST_STATE_UNFINISHED) choice.getKey().finish();
                }
            }
            drain();
        }
        return "no ending after " + STEPS + " actions at point " + hangouts.getCurrentPoint();
    }

    /** Every point seen must open its own step again, also after later ones were played. */
    private void replayPoints(int id, List<String> problems) throws Exception {
        var hangouts = player.getHangoutManager();
        for (var point : points(id)) {
            if (point.getAcceptQuest() == 0) continue;
            var state = chapter(id).getCoopPointListList().stream()
                    .filter(p -> p.getId() == point.getId()).findFirst().orElseThrow().getState();
            if (state == CoopPoint.State.State_UNSTARTED) {
                report.append("  point ").append(point.getId()).append(" was never opened\n");
                continue;
            }
            hangouts.cancelChapter(id);
            hangouts.startPoint(point.getId());
            drain();
            var step = player.getQuestManager().getQuestById(point.getAcceptQuest());
            if (step == null || step.getState() == QuestState.QUEST_STATE_UNSTARTED)
                problems.add("point " + point.getId() + " does not open step " + point.getAcceptQuest());
        }
        hangouts.cancelChapter(id);
        drain();
    }

    private boolean checkRewards(int id) throws Exception {
        long done = chapter(id).getFinishedEndCount();
        boolean right = true;
        for (var reward : chapter(id).getCoopRewardListList()) {
            var data = GameData.getCoopRewardDataMap().get(reward.getId());
            boolean due = done >= data.getRewardCond().get(0).getArgs()[1];
            right &= due == (reward.getState() == CoopReward.State.State_UNLOCK);
            player.getHangoutManager().takeReward(reward.getId());
            drain();
            var now = chapter(id).getCoopRewardListList().stream()
                    .filter(r -> r.getId() == reward.getId()).findFirst().orElseThrow().getState();
            right &= due == (now == CoopReward.State.State_TAKEN);
        }
        return right;
    }

    private void meetRequirements(int id) {
        var quests = player.getQuestManager();
        for (var cond : GameData.getCoopChapterDataMap().get(id).getUnlockCond()) {
            if (cond.getType().equals("COOP_COND_PLAYER_LEVEL")) player.setLevel(60);
            if (!cond.getType().equals("COOP_COND_FINISH_QUEST")) continue;
            var data = GameData.getQuestDataMap().get(cond.getArgs()[0]);
            assertNotNull(data, "chapter " + id + " waits for the unknown step " + cond.getArgs()[0]);
            var main = quests.getMainQuestById(data.getMainId());
            if (main == null) main = quests.addMainQuest(data);
            main.markFinishedQuietly(1);
            // Played normally, a quest with two last steps leaves one of them open.
            boolean otherEnd =
                    main.getChildQuests().values().stream()
                            .anyMatch(step -> step.getSubQuestId() != data.getSubId()
                                    && step.getQuestData().isFinishParent());
            if (otherEnd)
                main.getChildQuests().get(data.getSubId()).setState(QuestState.QUEST_STATE_UNSTARTED);
        }
    }

    /** A save point that a step waits for which could start once {@code step} is finished. */
    private int anySavePoint(int id, GameQuest step) {
        var quests = player.getQuestManager();
        var next = new ArrayList<Integer>();
        // At an ending the client reports that ending.
        int current = player.getHangoutManager().getCurrentPoint();
        var after = current == 0 ? null : GameData.getCoopPointDataMap().get(current).getPostPointList();
        if (after != null)
            for (int point : after) next.addAll(HangoutData.get().savePointsOfEnding(id, point));
        for (var data : GameData.getQuestDataMap().values()) {
            if (HangoutData.get().chapterOfQuest(data.getMainId()) != id
                    || quests.wasSubQuestStarted(data)) continue;
            var points = new ArrayList<Integer>();
            boolean open = true;
            for (var cond : data.getAcceptCond()) {
                int[] param = cond.getParam();
                if (cond.getType() == QuestCond.QUEST_COND_MAIN_COOP_ENTER_SAVE_POINT) {
                    points.add(param[1]);
                } else if (cond.getType() == QuestCond.QUEST_COND_STATE_EQUAL
                        && param[0] != step.getSubQuestId()) {
                    var other = quests.getQuestById(param[0]);
                    open &= (other == null ? 0 : other.getState().getValue()) == param[1];
                }
            }
            if (open) next.addAll(points);
        }
        return next.isEmpty() ? 1 : next.get(random.nextInt(next.size()));
    }

    private static boolean seenEnding(int id, QuestData.QuestContentCondition cond, Set<Integer> open) {
        if (cond.getType() != QuestContent.QUEST_CONTENT_MAIN_COOP_ENTER_SAVE_POINT) return false;
        return points(id).stream()
                .filter(p -> p.getType().equals("POINT_END") && !open.contains(p.getId()))
                .anyMatch(p -> HangoutData.get().savePointsOfEnding(id, p.getId()).contains(cond.getParam()[1]));
    }

    private String states(int id) {
        var text = new StringJoiner(" ");
        for (var main : player.getQuestManager().getMainQuests().values()) {
            if (HangoutData.get().chapterOfQuest(main.getParentQuestId()) != id) continue;
            if (main.isFinished()) text.add("[" + main.getParentQuestId() + " closed]");
            main.getChildQuests().values().stream()
                    .filter(step -> step.getState() != QuestState.QUEST_STATE_UNSTARTED)
                    .forEach(step -> text.add(step.getSubQuestId() + "=" + step.getState().getValue()));
        }
        return text.toString();
    }

    private String requirements(int id) {
        var text = new StringJoiner(", ", id + " at AR " + player.getLevel() + ": ", "");
        for (var cond : GameData.getCoopChapterDataMap().get(id).getUnlockCond()) {
            var step = player.getQuestManager().getQuestById(cond.getArgs()[0]);
            text.add(cond.getType() + Arrays.toString(cond.getArgs()) + (step == null ? "" : " " + step.getState()));
        }
        return text.toString();
    }

    private static boolean playable(QuestContent type) {
        return switch (type) {
            case QUEST_CONTENT_FAIL_DUNGEON,
                    QUEST_CONTENT_TEAM_DEAD,
                    QUEST_CONTENT_QUEST_STATE_EQUAL,
                    QUEST_CONTENT_QUEST_STATE_NOT_EQUAL -> false;
            default -> true;
        };
    }

    private CoopChapter chapter(int id) {
        return player.getHangoutManager().chapterProto(GameData.getCoopChapterDataMap().get(id));
    }

    private static List<CoopPointData> points(int id) {
        return GameData.getCoopPointDataMap().values().stream()
                .filter(p -> p.getChapterId() == id)
                .sorted(Comparator.comparingInt(CoopPointData::getId))
                .toList();
    }

    private static String type(int point) {
        return GameData.getCoopPointDataMap().get(point).getType();
    }

    private List<GameQuest> running(int id) {
        var running = new ArrayList<GameQuest>();
        for (var main : player.getQuestManager().getMainQuests().values()) {
            if (HangoutData.get().chapterOfQuest(main.getParentQuestId()) != id || main.isFinished()) continue;
            running.addAll(main.getActiveQuests());
        }
        running.sort(Comparator.comparingInt(GameQuest::getSubQuestId));
        return running;
    }

    private static void set(Class<?> type, Object target, String name, Object value)
            throws ReflectiveOperationException {
        var field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static void drain() throws Exception {
        var pool = (ThreadPoolExecutor) QuestManager.eventExecutor;
        do {
            pool.submit(() -> {}).get(30, TimeUnit.SECONDS);
        } while (!pool.getQueue().isEmpty());
    }
}
