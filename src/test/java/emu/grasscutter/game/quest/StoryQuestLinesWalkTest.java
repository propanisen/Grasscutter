package emu.grasscutter.game.quest;

import static org.junit.jupiter.api.Assertions.*;

import com.mongodb.client.MongoClients;
import emu.grasscutter.GameConstants;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.ServerResourceFixture;
import emu.grasscutter.config.Configuration;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.ResourceLoader;
import emu.grasscutter.data.excels.*;
import emu.grasscutter.database.DatabaseManager;
import emu.grasscutter.game.avatar.Avatar;
import emu.grasscutter.game.quest.enums.*;
import emu.grasscutter.game.reward.RewardConfiguration;
import emu.grasscutter.game.systems.InventorySystem;
import emu.grasscutter.game.systems.TestPlayers;
import emu.grasscutter.game.world.*;
import emu.grasscutter.net.proto.TribalChapterStateOuterClass.TribalChapterState;
import emu.grasscutter.server.game.GameServer;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Opens every Story Quest and every act of the Tribal Chronicles with what it needs, and plays it to
 * its last step without a game client: every main quest of a chapter must start by itself. A step
 * that needs the scene is finished by force, so this does not show that a step works in the game.
 * The report is {@code build/story-lines.txt}. Run like the story walk, with {@code
 * '*StoryQuestLinesWalkTest'}.
 */
@Tag("integration")
@EnabledIfEnvironmentVariable(named = "GRASSCUTTER_STORY_TEST", matches = "1")
@ExtendWith(ServerResourceFixture.class)
final class StoryQuestLinesWalkTest {
    private static String database;

    private final List<String> report = new ArrayList<>();
    private StoryWalkTest.StoryPlayer player;
    private static String last;

    @BeforeAll
    static void setUp() {
        database = "grasscutter_lines_" + UUID.randomUUID().toString().replace("-", "");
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
    void everyStoryQuestCanBePlayedToItsEnd() throws Exception {
        var server = TestPlayers.server();
        set(GameServer.class, server, "questSystem", new QuestSystem(server));
        set(GameServer.class, server, "inventorySystem", new InventorySystem(server));
        player = new StoryWalkTest.StoryPlayer(server, 990_000_003);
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

        var problems = new ArrayList<String>();
        var quests = player.getQuestManager();

        // Some lines wait for another one, so those before them are really played first.
        var chapters = new HashSet<Integer>();
        GameData.getPersonalLineDataMap().values().forEach(line -> chapters.add(line.getChapterId()));
        for (var line : GameData.getPersonalLineDataMap().values())
            for (int step : line.getPreQuestId())
                if (!chapters.contains(chapterOf(GameData.getQuestDataMap().get(step).getMainId())))
                    finishMainOf(step);

        var left = new TreeMap<>(GameData.getPersonalLineDataMap());
        while (!left.isEmpty()) {
            player.setLevel(60);
            var next = left.values().stream()
                    .filter(l -> StoryQuestLines.missingQuest(quests, l) == 0)
                    .findFirst();
            if (next.isEmpty()) {
                left.keySet().forEach(id -> problems.add("line " + id + " stays locked"));
                break;
            }
            var line = next.get();
            int id = line.getId();
            left.remove(id);
            player.setLevel(1);
            if (StoryQuestLines.neededLevel(line) > 1)
                assertEquals(StoryQuestLines.State.LOCKED_LEVEL, StoryQuestLines.stateOf(player, line));
            player.setLevel(60);
            assertEquals(
                    StoryQuestLines.State.CAN_UNLOCK, StoryQuestLines.stateOf(player, line), "line " + id);
            assertTrue(StoryQuestLines.unlock(player, line));
            drain();
            if (StoryQuestLines.stateOf(player, line) != StoryQuestLines.State.ONGOING) {
                problems.add("line " + id + " does not start");
                continue;
            }
            assertFalse(StoryQuestLines.unlock(player, line), "opened twice: " + id);
            play("line " + id, line.getChapterId(), problems);
        }
        write(problems);

        player.setLevel(60);
        var acts = new TreeMap<>(GameData.getTribalQuestChapterDataMap());
        assertEquals(18, acts.size());
        TribalChronicles.startOpen(player);
        for (var act : acts.values())
            assertEquals(
                    TribalChapterState.TribalChapterState_LOCK, TribalChronicles.stateOf(player, act));
        finishMainOf(GameData.getChapterDataMap().get(1500).getBeginQuestId());
        for (var act : acts.values())
            if (act.getPreMainQuestIds() != null)
                for (int main : act.getPreMainQuestIds())
                    finishMainOf(GameData.getMainQuestDataMap().get(main).getSubQuests()[0].getSubId());
        TribalChronicles.startOpen(player);
        drain();
        for (var act : acts.values()) {
            // The next act of the tribe is started by the end of the one before.
            if (!StoryQuestLines.started(quests, TribalChronicles.firstMainQuest(act))) {
                problems.add("tribal act " + act.getId() + " does not start");
                continue;
            }
            play("tribal act " + act.getId(), act.getChapterId(), problems);
        }
        write(problems);
        assertTrue(problems.isEmpty(), problems.toString());
    }

    private void write(List<String> problems) throws Exception {
        var file = Path.of("build", "story-lines.txt").toAbsolutePath();
        Files.createDirectories(file.getParent());
        Files.writeString(
                file,
                String.join("\n", report) + "\nProblems:\n  " + String.join("\n  ", problems) + "\n");
    }

    private void play(String name, int chapterId, List<String> problems) throws Exception {
        var quests = player.getQuestManager();
        int end = GameData.getChapterDataMap().get(chapterId).getEndQuestId();
        var forced = new HashMap<Integer, Integer>();
        int steps = 0;
        int waited = 0;
        // Where only hidden steps run, the player sees neither a goal nor a marker.
        var blind = new LinkedHashSet<String>();
        while (!StoryQuestLines.isDone(quests, end) && steps < 600) {
            var now = running(chapterId);
            // A cutscene plays by itself.
            if (!now.isEmpty()
                    && now.stream()
                            .flatMap(q -> q.getQuestData().getFinishCond().stream())
                            .noneMatch(c -> c.getType() == QuestContent.QUEST_CONTENT_FINISH_PLOT)
                    && now.stream().allMatch(q -> "QUEST_HIDDEN".equals(q.getQuestData().getShowType())))
                blind.add(now.stream().map(q -> String.valueOf(q.getSubQuestId())).sorted().toList().toString());
            var step = running(chapterId).stream()
                    .filter(q -> forced.getOrDefault(q.getSubQuestId(), 0) < 3)
                    .min(Comparator.comparingInt((GameQuest q) -> forced.getOrDefault(q.getSubQuestId(), 0))
                            .thenComparingInt(q -> failBranch(q) ? 1 : 0)
                            .thenComparingInt(GameQuest::getSubQuestId));
            if (step.isEmpty()) {
                // The next step may still be on its way.
                if (waited++ > 5) break;
                Thread.sleep(50);
                continue;
            }
            waited = 0;
            forced.merge(step.get().getSubQuestId(), 1, Integer::sum);
            // Steps with a time of day would fail again at once.
            for (var cond : step.get().getQuestData().getFinishCond())
                if (cond.getType() == QuestContent.QUEST_CONTENT_GAME_TIME_TICK)
                    player.getWorld().changeTime(Integer.parseInt(cond.getParamStr().split(",")[0].trim()) * 60 + 1, 0);
            last = name + " step " + step.get().getSubQuestId();
            step.get().finish();
            if (!settled()) {
                // Steps that fail and start each other again without end.
                var loop = new TreeSet<Integer>();
                for (int i = 0; i < 200; i++) {
                    running(chapterId).forEach(q -> loop.add(q.getSubQuestId()));
                    Thread.sleep(1);
                }
                problems.add(last + " starts an endless loop of " + loop);
                for (var main : quests.getMainQuests().values())
                    if (chapterOf(main.getParentQuestId()) == chapterId) main.markFinishedQuietly(1);
                drain();
                return;
            }
            steps++;
        }
        var mains = new StringJoiner(" ");
        for (var main : new TreeMap<>(quests.getMainQuests()).values())
            if (chapterOf(main.getParentQuestId()) == chapterId)
                mains.add(main.getParentQuestId() + (main.isFinished() ? "" : "(open)"));
        report.add(name + ": " + steps + " steps, " + mains + (blind.isEmpty() ? "" : " NO GOAL SHOWN AT " + blind));
        if (!StoryQuestLines.isDone(quests, end)) {
            var open = new StringJoiner(", ");
            running(chapterId).forEach(q -> open.add(q.getSubQuestId() + " " + StoryWalkTest.describe(q)));
            for (var main : quests.getMainQuests().values())
                if (chapterOf(main.getParentQuestId()) == chapterId && !main.isFinished())
                    open.add(main.getChildQuests().values().stream()
                            .sorted(Comparator.comparingInt(q -> q.getQuestData().getOrder()))
                            .map(q -> q.getSubQuestId() % 100 + "=" + q.getState().getValue())
                            .toList().toString());
            problems.add(name + " (chapter " + chapterId + ") does not reach " + end + "; played " + mains + "; open: " + open);
        }
    }

    /** Steps that only wait for a failure or another quest, rather not finished. */
    private static boolean failBranch(GameQuest quest) {
        var conditions = quest.getQuestData().getFinishCond();
        return conditions == null
                || conditions.isEmpty()
                || conditions.stream().allMatch(c -> switch ((QuestContent) c.getType()) {
                    case QUEST_CONTENT_FAIL_DUNGEON,
                            QUEST_CONTENT_TEAM_DEAD,
                            QUEST_CONTENT_QUEST_STATE_EQUAL,
                            QUEST_CONTENT_QUEST_STATE_NOT_EQUAL -> true;
                    default -> false;
                });
    }

    private void finishMainOf(int step) {
        var quests = player.getQuestManager();
        var data = GameData.getQuestDataMap().get(step);
        assertNotNull(data, "unknown step " + step);
        var main = quests.getMainQuestById(data.getMainId());
        if (main == null) main = quests.addMainQuest(data);
        if (!main.isFinished()) main.markFinishedQuietly(1);
    }

    private static int chapterOf(int mainQuestId) {
        var main = GameData.getMainQuestDataMap().get(mainQuestId);
        return main == null ? 0 : main.getChapterId();
    }

    private List<GameQuest> running(int chapterId) {
        var running = new ArrayList<GameQuest>();
        for (var main : player.getQuestManager().getMainQuests().values())
            if (chapterOf(main.getParentQuestId()) == chapterId && !main.isFinished())
                running.addAll(main.getActiveQuests());
        return running;
    }

    private static void set(Class<?> type, Object target, String name, Object value)
            throws ReflectiveOperationException {
        var field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static boolean settled() throws Exception {
        var pool = (ThreadPoolExecutor) QuestManager.eventExecutor;
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        do {
            pool.submit(() -> {}).get(30, TimeUnit.SECONDS);
        } while (!pool.getQueue().isEmpty() && System.nanoTime() < end);
        return pool.getQueue().isEmpty();
    }

    private static void drain() throws Exception {
        var pool = (ThreadPoolExecutor) QuestManager.eventExecutor;
        do {
            pool.submit(() -> {}).get(30, TimeUnit.SECONDS);
        } while (!pool.getQueue().isEmpty());
    }
}
