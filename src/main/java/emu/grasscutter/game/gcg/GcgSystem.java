package emu.grasscutter.game.gcg;

import com.google.protobuf.MessageLite;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.TalkConfigData;
import emu.grasscutter.data.excels.gcg.GcgWorldLevelData;
import emu.grasscutter.data.excels.quest.QuestData;
import emu.grasscutter.game.player.*;
import emu.grasscutter.game.quest.GameQuest;
import emu.grasscutter.game.quest.enums.*;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GCGDuelMessages.*;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;

import emu.grasscutter.server.packet.send.PacketWindy;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Starts the card games of the players, takes them to the table and back again. */
public final class GcgSystem {
    /** The table stands in a dungeon of its own. */
    private static final int DUNGEON = 2162;

    /** The quest that teaches the game; before it nobody plays cards. */
    private static final int INTRO_QUEST = 70665;

    /** The short form of it, for players who meet the game elsewhere first. */
    private static final int SHORT_INTRO_QUEST = 70526;

    private static final int WON = 1, LOST = 2;

    private static final Map<Player, Session> SESSIONS = new ConcurrentHashMap<>();
    /** Players who want to watch instead of playing. */
    private static final Set<Player> AUTO = ConcurrentHashMap.newKeySet();

    private static final AtomicInteger LAST_GAME = new AtomicInteger();

    /** Which game somebody wants to play. */
    public record Level(GCGLevelType type, int configId, int id) {}

    /** What a level is played with; the lessons keep the order of their cards. */
    record Setup(GcgRules.Deck own, GcgRules.Deck other, GcgRules.Skill skill, GcgRules.Mode mode) {}

    private static final class Session {
        Level level;
        Setup setup;
        volatile GcgDuel duel;
        volatile boolean settled;
        /** The scene of the duel once the player went there, 0 before. */
        volatile int room;
        /** How far the player got in a group of lessons. */
        int progress;

        int scene;
        Position position;
    }

    private GcgSystem() {}

    // --- choosing the game -----------------------------------------------------------------

    /** The number of the game a request means, or 0 if there is none. */
    static int levelOf(GCGLevelType type, int configId, int levelId) {
        if (type == GCGLevelType.GCG_LEVEL_TYPE_QUEST) {
            var quest = GameData.getGcgQuestLevelDataMap().get(configId);
            if (quest != null) return quest.getLevelId();
            // A few steps are missing there, but name the game themselves.
            var step = GameData.getQuestDataMap().get(configId);
            var condition = step == null ? null : cardCondition(step);
            if (condition == null || condition.getType() != QuestContent.QUEST_CONTENT_GCG_LEVEL_WIN)
                return 0;
            int game = condition.getParam()[0];
            return GameData.getGcgGameDataMap().containsKey(game) ? game : 0;
        }
        if (type == GCGLevelType.GCG_LEVEL_TYPE_GUIDE_GROUP) {
            var group = GameData.getGcgGameGroupDataMap().get(configId);
            if (group == null) return 0;
            return group.getLevelList().contains(levelId) ? levelId : group.getLevelList().get(0);
        }
        if (type == GCGLevelType.GCG_LEVEL_TYPE_WORLD && levelId == 0) {
            var opponent = GameData.getGcgWorldLevelDataMap().get(configId);
            return opponent == null ? 0 : opponent.getLevelId();
        }
        return GameData.getGcgGameDataMap().containsKey(levelId) ? levelId : 0;
    }

    static GCGGameBusinessType businessOf(GCGLevelType type) {
        return switch (type) {
            case GCG_LEVEL_TYPE_CONST ->
                    GCGGameBusinessType.GCG_GAME_BUSINESS_TYPE_CONST_CHALLENGE;
            case GCG_LEVEL_TYPE_WEEK -> GCGGameBusinessType.GCG_GAME_BUSINESS_TYPE_WEEK_CHALLENGE;
            case GCG_LEVEL_TYPE_WORLD ->
                    GCGGameBusinessType.GCG_GAME_BUSINESS_TYPE_WORLD_CHALLENGE;
            case GCG_LEVEL_TYPE_BOSS -> GCGGameBusinessType.GCG_GAME_BUSINESS_TYPE_BOSS_CHALLENGE;
            case GCG_LEVEL_TYPE_CHARACTER ->
                    GCGGameBusinessType.GCG_GAME_BUSINESS_TYPE_TAVERN_CHALLENGE;
            case GCG_LEVEL_TYPE_BREAK ->
                    GCGGameBusinessType.GCG_GAME_BUSINESS_TYPE_BREAK_CHALLENGE;
            case GCG_LEVEL_TYPE_QUEST -> GCGGameBusinessType.GCG_GAME_BUSINESS_TYPE_QUEST;
            case GCG_LEVEL_TYPE_GUIDE_GROUP ->
                    GCGGameBusinessType.GCG_GAME_BUSINESS_TYPE_GUIDE_GROUP;
            default -> GCGGameBusinessType.GCG_GAME_BUSINESS_TYPE_OTHER;
        };
    }

    private static GcgRules.Deck deck(int id, boolean fixed) {
        var deck = GameData.getGcgDeckDataMap().get(id);
        if (deck == null || deck.getCharacterList() == null) return null;
        return new GcgRules.Deck(
                deck.getCharacterList(),
                deck.getCardList() == null ? List.of() : deck.getCardList(),
                fixed);
    }

    /** Whether a level is played with the player's own cards. */
    static boolean needsDeck(int level) {
        var game = GameData.getGcgGameDataMap().get(level);
        return game != null && game.getCardGroupId() <= 0;
    }

    /**
     * What a level is played with, or null if there is something missing.
     *
     * @param mine the player's own deck, for the levels that bring none
     */
    static Setup setupOf(Level level, GcgRules.Deck mine) {
        var game = GameData.getGcgGameDataMap().get(level.id());
        if (game == null) return null;
        boolean lesson = isLesson(level);
        var own = game.getCardGroupId() > 0 ? deck(game.getCardGroupId(), lesson) : mine;
        var other = deck(game.getEnemyCardGroupId(), lesson);
        if (own == null || other == null) return null;
        var skill =
                switch (level.type()) {
                    case GCG_LEVEL_TYPE_QUEST, GCG_LEVEL_TYPE_GUIDE_GROUP -> GcgRules.Skill.EASY;
                    case GCG_LEVEL_TYPE_BOSS -> GcgRules.Skill.HARD;
                    default -> GcgRules.Skill.NORMAL;
                };
        var mode = GcgLessons.modeOf(level.id(), game.isAdventure());
        return new Setup(own, other, skill, GcgSpecialRules.addTo(mode, level.id()));
    }

    private static boolean unlocked(Player player) {
        var quests = player.getQuestManager();
        var other = quests.getMainQuestById(SHORT_INTRO_QUEST);
        return quests.getMainQuestById(INTRO_QUEST) != null || other != null && other.isFinished();
    }

    /** The step in which the player gets the card case, which finds others who play. */
    private static final int CARD_CASE_STEP = 7066510;

    private static boolean hasCardCase(Player player) {
        var quests = player.getQuestManager();
        var other = quests.getMainQuestById(SHORT_INTRO_QUEST);
        if (other != null && other.isFinished()) return true;
        var intro = quests.getMainQuestById(INTRO_QUEST);
        if (intro == null) return false;
        if (intro.isFinished()) return true;
        var step = intro.getChildQuestById(CARD_CASE_STEP);
        return step != null && step.getState() == QuestState.QUEST_STATE_FINISHED;
    }

    /** The level as a card player; 0 for somebody who has not learned the game. */
    public static int levelOf(Player player) {
        return hasCardCase(player) ? GcgCollection.of(player).level : 0;
    }

    /** Everybody in the world who plays against somebody with these main quests behind them. */
    static List<Integer> opponents(java.util.function.IntPredicate finished) {
        return GameData.getGcgWorldLevelDataMap().values().stream()
                .filter(
                        opponent ->
                                opponent.getUnlockCond() == null
                                        || opponent.getUnlockCond().equals("GCG_LEVEL_UNLOCK_QUEST")
                                                && finished.test(opponent.getUnlockParam()))
                .map(GcgWorldLevelData::getId)
                .sorted()
                .toList();
    }

    /** What the client was last told; it offers a game in a conversation only with these. */
    private static final Map<Player, List<Object>> OPPONENTS = new ConcurrentHashMap<>();

    private static void tellOpponents(Player player) {
        if (!hasCardCase(player)) return;
        var quests = player.getQuestManager();
        var open =
                opponents(
                        id -> {
                            var quest = quests.getMainQuestById(id);
                            return quest != null && quest.isFinished();
                        });
        var cats = GcgTavern.cats(player);
        var known = new java.util.ArrayList<Object>(open);
        known.addAll(cats);
        if (known.equals(OPPONENTS.put(player, known))) return;
        send(
                player,
                PacketOpcodes.GCGLevelChallengeNotify,
                GCGLevelChallengeNotify.newBuilder()
                        .addAllUnlockWorldChallengeList(open)
                        .addAllUnlockBossChallengeList(cats)
                        .addAllLevelList(GcgCollection.finishedLevels(player))
                        .build());
    }

    // --- starting --------------------------------------------------------------------------

    /**
     * Starts a game and tells the player where to go.
     *
     * @param answer gets the return code, before the client hears anything else about the game
     */
    public static void start(
            Player player,
            GCGLevelType type,
            int configId,
            int levelId,
            java.util.function.IntConsumer answer) {
        Grasscutter.getLogger()
                .debug("Card game wanted: {} {} {}", type, configId, levelId);
        int id =
                GcgTavern.isPlayedThere(type)
                        ? GcgTavern.levelOf(player, type, configId, levelId)
                        : levelOf(type, configId, levelId);
        int error = 0;
        if (id == 0) error = Retcode.RET_GCG_GAME_ID_INVALID_VALUE;
        // A quest goes on even for somebody who never learned the game.
        else if (type != GCGLevelType.GCG_LEVEL_TYPE_QUEST && !unlocked(player))
            error = Retcode.RET_GCG_CONST_LEVEL_LOCKED_VALUE;
        else if (player.getWorld() == null || player.getWorld().isMultiplayer())
            error = Retcode.RET_GCG_NOT_IN_SELF_WORLD_VALUE;
        else if (SESSIONS.containsKey(player)) error = Retcode.RET_GCG_ALREADY_IN_DUEL_VALUE;
        else if (needsDeck(id) && GcgCollection.current(player) == null)
            error = Retcode.RET_GCG_CUR_DECK_INVALID_VALUE;
        if (error != 0) {
            Grasscutter.getLogger()
                    .debug(
                            "Card game {} {} {} refused for uid {}: {}",
                            type,
                            configId,
                            levelId,
                            player.getUid(),
                            error);
            answer.accept(error);
            return;
        }
        var session = new Session();
        session.scene = player.getSceneId();
        session.position = new Position(player.getPosition());
        if (SESSIONS.putIfAbsent(player, session) != null) {
            answer.accept(Retcode.RET_GCG_ALREADY_IN_DUEL_VALUE);
            return;
        }
        deal(player, session, new Level(type, configId, id))
                .whenCompleteAsync(
                        (nothing, failed) -> {
                            if (failed != null) {
                                SESSIONS.remove(player, session);
                                Grasscutter.getLogger()
                                        .error("Card game {} cannot start", id, failed);
                                answer.accept(Retcode.RET_GCG_FIND_GAME_MODE_FAIL_VALUE);
                                return;
                            }
                            answer.accept(0);
                            enter(player, session);
                        });
    }

    /**
     * Some conversations end at the card table. The client does not ask for the game after every one
     * of them, so the server starts it if nothing came.
     */
    public static void onTalk(Player player, int talkId) {
        // After these the client shows the decks first and asks for the game itself.
        for (var opponent : GameData.getGcgWorldLevelDataMap().values()) {
            if (opponent.getTalkId() == talkId) return;
        }
        var talk = GameData.getTalkConfigDataMap().get(talkId);
        if (talk == null || talk.getSteps().isEmpty()) return;
        var quest = player.getQuestManager().getMainQuestById(talk.getQuestId());
        if (quest == null) return;
        var steps =
                quest.getChildQuests().values().stream()
                        .filter(
                                step ->
                                        step.getState() == QuestState.QUEST_STATE_UNFINISHED
                                                // The talk itself leads to the duel here.
                                                || step.getState() == QuestState.QUEST_STATE_UNSTARTED
                                                        && GcgCollection.isPromotion(talk.getQuestId()))
                        .map(GameQuest::getQuestData)
                        .toList();
        var level = duelAfter(talk, steps);
        if (level != null) startLater(player, level, talkId);
    }

    /**
     * A few steps of quests are nothing but a duel and name nobody to talk to. If the client does not
     * ask for the game, the quest would stop there, also after leaving in the middle of the duel.
     */
    public static void onQuestStep(Player player, QuestData step) {
        var level = duelOf(step);
        if (level != null) startWhenThere(player, step.getSubId(), level, 30);
    }

    private static void startWhenThere(Player player, int stepId, Level level, int tries) {
        player.getServer()
                .getScheduler()
                .scheduleDelayedTask(
                        () -> {
                            var step = player.getQuestManager().getQuestById(stepId);
                            if (tries <= 0
                                    || !player.isOnline()
                                    || SESSIONS.containsKey(player)
                                    || step == null
                                    || step.getState() != QuestState.QUEST_STATE_UNFINISHED) return;
                            if (player.getSceneLoadState() != Player.SceneLoadState.LOADED) {
                                startWhenThere(player, stepId, level, tries - 1);
                                return;
                            }
                            Grasscutter.getLogger()
                                    .debug("Card game {} starts with quest step {}", level.id(), stepId);
                            start(player, level.type(), level.configId(), level.id(), error -> {});
                        },
                        3);
    }

    /** The game of a step that is only a duel and leads to nobody, or null. */
    static Level duelOf(QuestData step) {
        var condition = cardCondition(step);
        if (condition == null
                || condition.getType() != QuestContent.QUEST_CONTENT_GCG_LEVEL_WIN
                || condition.getParam()[1] != WON
                || step.getGuide() != null && "QUEST_GUIDE_NPC".equals(step.getGuide().getType()))
            return null;
        int game = condition.getParam()[0];
        // An opponent in the world shows the decks first, and then the client asks.
        for (var opponent : GameData.getGcgWorldLevelDataMap().values()) {
            if (opponent.getLevelId() == game) return null;
        }
        // A step behind a duel only counts how it ended.
        if (step.getAcceptCond() != null) {
            for (var before : step.getAcceptCond()) {
                if (before.getType() != QuestCond.QUEST_COND_STATE_EQUAL) continue;
                var other = GameData.getQuestDataMap().get(before.getParam()[0]);
                if (other != null && cardCondition(other) != null) return null;
            }
        }
        int level = levelOf(GCGLevelType.GCG_LEVEL_TYPE_QUEST, step.getSubId(), 0);
        return level == 0
                ? null
                : new Level(GCGLevelType.GCG_LEVEL_TYPE_QUEST, step.getSubId(), level);
    }

    /** Leaves the client the time to ask for the game itself. */
    private static void startLater(Player player, Level level, int talkId) {
        player.getServer()
                .getScheduler()
                .scheduleDelayedTask(
                        () -> {
                            if (SESSIONS.containsKey(player) || !player.isOnline()) return;
                            Grasscutter.getLogger()
                                    .debug("Card game {} starts after talk {}", level.id(), talkId);
                            start(player, level.type(), level.configId(), level.id(), error -> {});
                        },
                        2);
    }

    /** The game that follows a conversation, or null. */
    static Level duelAfter(TalkConfigData talk, List<QuestData> running) {
        for (var step : running) {
            var guide = step.getGuide();
            if (guide == null
                    || !"QUEST_GUIDE_NPC".equals(guide.getType())
                    || guide.getParam() == null
                    || guide.getParam().isEmpty()
                    || talk.getNpcId() == null
                    || talk.getNpcId().stream()
                            .noneMatch(npc -> guide.getParam().get(0).equals(npc.toString()))) continue;
            // After a lost game the talk waits for the step that counted the loss.
            if (talk.getSteps().stream()
                    .map(id -> GameData.getQuestDataMap().get((int) id))
                    .noneMatch(other -> other != null && cardCondition(other) != null)) continue;
            var condition = cardCondition(step);
            if (condition == null) continue;
            var type =
                    condition.getType() == QuestContent.QUEST_CONTENT_GCG_GUIDE_PROGRESS
                            ? GCGLevelType.GCG_LEVEL_TYPE_GUIDE_GROUP
                            : GCGLevelType.GCG_LEVEL_TYPE_QUEST;
            int config =
                    type == GCGLevelType.GCG_LEVEL_TYPE_QUEST
                            ? step.getSubId()
                            : condition.getParam()[0];
            int level = levelOf(type, config, 0);
            if (level != 0) return new Level(type, config, level);
        }
        return null;
    }

    /** The step that leads to the duel of a quest: the talk with the opponent, or 0. */
    static int stepBefore(int level) {
        for (var step : GameData.getQuestDataMap().values()) {
            var condition = cardCondition(step);
            if (condition == null
                    || condition.getParam()[0] != level
                    || step.getGuide() == null
                    || step.getAcceptCond() == null) continue;
            for (var before : step.getAcceptCond()) {
                if (before.getType() == QuestCond.QUEST_COND_STATE_EQUAL) return before.getParam()[0];
            }
        }
        return 0;
    }

    private static QuestData.QuestContentCondition cardCondition(QuestData step) {
        if (step.getFinishCond() == null) return null;
        for (var condition : step.getFinishCond()) {
            if (condition.getType() == QuestContent.QUEST_CONTENT_GCG_LEVEL_WIN
                    || condition.getType() == QuestContent.QUEST_CONTENT_GCG_GUIDE_PROGRESS)
                return condition;
        }
        return null;
    }

    /** What the client has to know about a player's cards before it opens anything of the game. */
    public static void onLogin(Player player) {
        GcgCollection.sendAll(player);
        GcgCollection.invite(player);
        OPPONENTS.remove(player);
        for (var quest : player.getQuestManager().getActiveMainQuests()) {
            for (var step : quest.getChildQuests().values()) {
                if (step.getState() == QuestState.QUEST_STATE_UNFINISHED && step.getQuestData() != null)
                    onQuestStep(player, step.getQuestData());
            }
        }
        if (hasCardCase(player)) tellOpponents(player);
        else {
            send(
                    player,
                    PacketOpcodes.GCGLevelChallengeNotify,
                    GCGLevelChallengeNotify.getDefaultInstance());
        }
    }

    private static CompletableFuture<GcgMatch> deal(Player player, Session session, Level level) {
        var setup = setupOf(level, GcgCollection.current(player));
        if (setup == null) {
            return CompletableFuture.failedFuture(
                    new IllegalArgumentException("no decks for game " + level.id()));
        }
        session.level = level;
        session.setup = setup;
        session.settled = false;
        var duel =
                new GcgDuel(
                        level.id(),
                        businessOf(level.type()),
                        List.of(
                                GCGControllerShowInfo.newBuilder()
                                        .setControllerId(1)
                                        .setNickName(player.getNickname())
                                        .setProfilePicture(
                                                ProfilePictureHelper.toProto(player.getHeadImage()))
                                        .build(),
                                GCGControllerShowInfo.newBuilder().setControllerId(2).build()),
                        new GcgDuel.Client() {
                            @Override
                            public void send(int opcode, MessageLite message) {
                                GcgSystem.send(player, opcode, message);
                            }

                            @Override
                            public void onEnd(int winner, GCGEndReason reason) {
                                // The rules hold the duel here. Whoever changes the player has to wait
                                // for the server's tick, which waits for the duel.
                                CompletableFuture.runAsync(
                                                () -> settle(player, session, winner, reason))
                                        .exceptionally(failed -> {
                                            Grasscutter.getLogger()
                                                    .error("Card game result failed", failed);
                                            return null;
                                        });
                            }

                            @Override
                            public void onFailed(String error) {
                                Grasscutter.getLogger().error("Card game {}: {}", level.id(), error);
                                CompletableFuture.runAsync(() -> leave(player));
                            }
                        });
        session.duel = duel;
        if (AUTO.contains(player) && allowsAuto(level)) duel.setAuto(true);
        return duel.start(
                setup.own(),
                setup.other(),
                ThreadLocalRandom.current().nextInt(1, Integer.MAX_VALUE),
                setup.skill(),
                setup.mode());
    }

    private static void enter(Player player, Session session) {
        sendBrief(player, session);
        if (player.getServer().getDungeonSystem().enterDungeon(player, 0, DUNGEON, true)) {
            // A login in the middle of a game starts where the player sat down.
            player.setPrevSceneForDungeon(session.scene);
            player.setPrevPosForDungeon(new Position(session.position));
            session.room = player.getSceneId();
            return;
        }
        SESSIONS.remove(player, session);
        session.duel.giveUp();
    }

    private static void sendBrief(Player player, Session session) {
        var setup = session.setup;
        int game = LAST_GAME.incrementAndGet();
        send(
                player,
                PacketOpcodes.GCGGameBriefDataNotify,
                GCGGameBriefDataNotify.newBuilder()
                        .setIsNewGame(true)
                        .setGcgBriefData(
                                GCGGameBriefData.newBuilder()
                                        .setBusinessType(businessOf(session.level.type()))
                                        .setGameId(session.level.id())
                                        .setGameUid(game)
                                        .setVerifyCode(game)
                                        .addPlayerBriefList(
                                                GCGPlayerBriefData.newBuilder()
                                                        .setControllerId(1)
                                                        .setUid(player.getUid())
                                                        .setNickName(player.getNickname())
                                                        .setProfilePicture(
                                                                ProfilePictureHelper.toProto(
                                                                        player.getHeadImage()))
                                                        .addAllCardIdList(setup.own().characters()))
                                        .addPlayerBriefList(
                                                GCGPlayerBriefData.newBuilder()
                                                        .setControllerId(2)
                                                        .addAllCardIdList(
                                                                setup.other().characters())))
                        .build());
    }

    // --- playing ---------------------------------------------------------------------------

    static void send(Player player, int opcode, MessageLite message) {
        var packet = new BasePacket(opcode);
        packet.setData(message);
        player.sendPacket(packet);
    }

    private static GcgDuel duelOf(Player player) {
        var session = SESSIONS.get(player);
        return session == null ? null : session.duel;
    }

    /** The client loaded the table and wants to know what lies on it. */
    public static void ask(Player player) {
        var duel = duelOf(player);
        if (duel != null) {
            duel.ask();
            return;
        }
        send(
                player,
                PacketOpcodes.GCGAskDuelRsp,
                GCGAskDuelRsp.newBuilder().setRetcode(Retcode.RET_GCG_GAME_NOT_RUNNING_VALUE).build());
    }

    /** The client asks until both sides are there; the server always is. */
    public static void prepare(Player player) {
        var duel = duelOf(player);
        if (duel != null) {
            duel.prepare(System.currentTimeMillis());
            var session = SESSIONS.get(player);
            if (session != null && allowsAuto(session.level)) showAuto(player);
            return;
        }
        send(
                player,
                PacketOpcodes.GCGDuelPrepareRsp,
                GCGDuelPrepareRsp.newBuilder()
                        .setRetcode(Retcode.RET_GCG_GAME_NOT_RUNNING_VALUE)
                        .build());
    }

    public static void ready(Player player) {
        var duel = duelOf(player);
        if (duel != null) {
            duel.ready();
            return;
        }
        send(
                player,
                PacketOpcodes.GCGInitFinishRsp,
                GCGInitFinishRsp.newBuilder()
                        .setRetcode(Retcode.RET_GCG_GAME_NOT_RUNNING_VALUE)
                        .build());
    }

    public static void operate(Player player, GCGOperationReq request) {
        var duel = duelOf(player);
        if (duel != null) {
            duel.operate(request);
            return;
        }
        send(
                player,
                PacketOpcodes.GCGOperationRsp,
                GCGOperationRsp.newBuilder()
                        .setOpSeq(request.getOpSeq())
                        .setRetcode(Retcode.RET_GCG_GAME_NOT_RUNNING_VALUE)
                        .build());
    }

    public static void onTick(Player player) {
        if (player.hasSentLoginPackets()) {
            tellOpponents(player);
            if (hasCardCase(player)) {
                GcgTavern.onTick(player);
                GcgHandbook.onTick(player);
            }
        }
        if (SESSIONS.isEmpty()) return;
        var session = SESSIONS.get(player);
        if (session != null && session.room != 0 && session.room != player.getSceneId()) {
            // Teleported away: without this the player could never start another game.
            if (SESSIONS.remove(player, session)) {
                session.duel.giveUp();
                reportProgress(player, session);
            }
            return;
        }
        var duel = duelOf(player);
        if (duel != null) duel.onTick(System.currentTimeMillis());
    }

    /** The teacher says what to do, so the player has to do it. */
    static boolean isLesson(Level level) {
        return level != null && level.type() == GCGLevelType.GCG_LEVEL_TYPE_GUIDE_GROUP;
    }

    /** The first real duel of the intro quest, which is still part of learning the game. */
    private static final int FIRST_DUEL = 30111;

    /** Whether the server may play the player's cards in this game. */
    static boolean allowsAuto(Level level) {
        return !isLesson(level) && (level == null || level.id() != FIRST_DUEL);
    }

    /** Lets the server play the player's cards in this and the next games, until the logout. */
    public static void setAuto(Player player, boolean on) {
        if (pressAuto(player, on)) showAuto(player);
    }

    /** The player pressed the button, which already shows the new state. */
    public static boolean pressAuto(Player player, boolean on) {
        if (on) AUTO.add(player);
        else AUTO.remove(player);
        var session = SESSIONS.get(player);
        if (session == null || session.duel == null || !allowsAuto(session.level))
            return false;
        session.duel.setAuto(on);
        return true;
    }

    /** Puts the button for it on the player's table. */
    private static void showAuto(Player player) {
        if (player.getSession().isMobile()) return;
        player.sendPacket(
                new PacketWindy(
                        GcgAutoButton.script(
                                AUTO.contains(player), player.getSession().getLanguage())));
    }

    /** Asks a character to come to the tavern for a duel. */
    public static void invite(Player player, GCGTCInviteReq request) {
        GcgTavern.invite(player, request);
    }

    // --- the end ---------------------------------------------------------------------------

    /** Starts the game of an opponent in the world, wherever the player is; tells the return code. */
    public static void startWorldGame(Player player, int game, java.util.function.IntConsumer answer) {
        for (var opponent : GameData.getGcgWorldLevelDataMap().values()) {
            if (opponent.getLevelId() != game) continue;
            start(player, GCGLevelType.GCG_LEVEL_TYPE_WORLD, opponent.getId(), game, answer);
            return;
        }
        answer.accept(Retcode.RET_GCG_GAME_ID_INVALID_VALUE);
    }

    /** Lets the player win the running game at once; false if there is none. */
    public static boolean win(Player player) {
        var session = SESSIONS.get(player);
        if (session == null || session.settled) return false;
        session.duel.win();
        return true;
    }

    private static void settle(Player player, Session session, int winner, GCGEndReason reason) {
        session.settled = true;
        var level = session.level;
        boolean won = winner == 1;
        var result =
                GCGSettleNotify.newBuilder()
                        .setGameId(level.id())
                        .setBusinessType(businessOf(level.type()))
                        .setWinControllerId(winner)
                        .setIsWin(won)
                        .setReason(reason);
        if (won) {
            GcgCollection.reward(player, GcgTavern.goalsOf(level.id()), session.duel.score(), result);
            GcgTavern.onWon(player, level, result);
            if (needsDeck(level.id())) GcgCollection.improve(player, session.setup.own().characters());
        }
        send(player, PacketOpcodes.GCGSettleNotify, result.build());
        GcgTavern.onEnd(player, level, won);
        var quests = player.getQuestManager();
        quests.queueEvent(
                QuestContent.QUEST_CONTENT_GCG_LEVEL_WIN, level.id(), won ? WON : LOST);
        if (won && level.type() == GCGLevelType.GCG_LEVEL_TYPE_GUIDE_GROUP) {
            var lessons = GameData.getGcgGameGroupDataMap().get(level.configId()).getLevelList();
            session.progress = lessons.indexOf(level.id()) + 1;
            if (session.progress == lessons.size()) reportProgress(player, session);
        }
    }

    private static void reportProgress(Player player, Session session) {
        if (session.progress == 0) return;
        player.getQuestManager()
                .queueEvent(
                        QuestContent.QUEST_CONTENT_GCG_GUIDE_PROGRESS,
                        session.level.configId(),
                        session.progress);
        session.progress = 0;
    }

    /** What the player chose under the result; returns the return code. */
    public static int choose(Player player, GCGSettleOption option) {
        var session = SESSIONS.get(player);
        if (session == null) return Retcode.RET_GCG_SETTLE_NOT_IN_DUNGEON_VALUE;
        if (!session.settled) return Retcode.RET_GCG_SETTLE_STILL_IN_DUEL_VALUE;
        var level = session.level;
        int next = level.id();
        switch (option) {
            case GCG_SETTLE_OPTION_OPT_RESTART -> {
                // The same game again.
            }
            case GCG_SETTLE_OPTION_OPT_CONTINUE -> {
                var group = GameData.getGcgGameGroupDataMap().get(level.configId());
                if (level.type() != GCGLevelType.GCG_LEVEL_TYPE_GUIDE_GROUP || group == null) {
                    return Retcode.RET_GCG_UNSUPPORT_SETTLE_OPTION_VALUE;
                }
                int place = group.getLevelList().indexOf(level.id()) + 1;
                if (place >= group.getLevelList().size()) {
                    return Retcode.RET_GCG_GUIDE_LEVEL_ALREADY_FINISHED_VALUE;
                }
                next = group.getLevelList().get(place);
            }
            default -> {
                return 0;
            }
        }
        var wanted = new Level(level.type(), level.configId(), next);
        var mine = GcgCollection.current(player);
        if (needsDeck(next) && mine == null) return Retcode.RET_GCG_CUR_DECK_INVALID_VALUE;
        if (setupOf(wanted, mine) == null) return Retcode.RET_GCG_GAME_ID_INVALID_VALUE;
        return 0;
    }

    /** Does what {@link #choose} allowed, after the client got its answer. */
    public static void follow(Player player, GCGSettleOption option) {
        var session = SESSIONS.get(player);
        if (session == null) return;
        if (option != GCGSettleOption.GCG_SETTLE_OPTION_OPT_RESTART
                && option != GCGSettleOption.GCG_SETTLE_OPTION_OPT_CONTINUE) {
            leave(player);
            return;
        }
        var level = session.level;
        int id = level.id();
        if (option == GCGSettleOption.GCG_SETTLE_OPTION_OPT_CONTINUE) {
            var lessons = GameData.getGcgGameGroupDataMap().get(level.configId()).getLevelList();
            id = lessons.get(lessons.indexOf(id) + 1);
        }
        deal(player, session, new Level(level.type(), level.configId(), id))
                .whenCompleteAsync(
                        (match, failed) -> {
                            if (failed == null) {
                                // The client only opens a table when it enters the room.
                                enter(player, session);
                                return;
                            }
                            Grasscutter.getLogger().error("Card game cannot start", failed);
                            leave(player);
                        });
    }

    /** Takes the player back to where the game was started; false if there is no game. */
    public static boolean leave(Player player) {
        var session = SESSIONS.remove(player);
        if (session == null) return false;
        session.duel.giveUp();
        reportProgress(player, session);
        player.getServer()
                .getDungeonSystem()
                .exitDungeon(player, session.scene, session.position);
        return true;
    }

    /** The player is gone; the game counts as given up. */
    public static void onLogout(Player player) {
        AUTO.remove(player);
        OPPONENTS.remove(player);
        GcgTavern.onLogout(player);
        GcgHandbook.onLogout(player);
        var session = SESSIONS.remove(player);
        if (session != null) session.duel.giveUp();
    }
}
