package emu.grasscutter.game.gcg;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.gcg.*;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.gcg.GcgRecord.Guest;
import emu.grasscutter.game.inventory.GameItem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.player.Player.SceneLoadState;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.props.EnterReason;
import emu.grasscutter.game.quest.enums.QuestState;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.game.world.data.TeleportProperties;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.EnterTypeOuterClass.EnterType;
import emu.grasscutter.net.proto.GCGDuelMessages.*;
import emu.grasscutter.net.proto.ItemParamOuterClass.ItemParam;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.server.event.player.PlayerTeleportEvent.TeleportType;
import emu.grasscutter.utils.ServerClock;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.random.RandomGenerator;

/** Who sits in the tavern: the regulars, the guests of the week and an invited character. */
final class GcgTavern {
    private static final int SCENE = 1076;

    /** The hour of the reset; below this level one guest comes a day, later all on Monday. */
    private static final int GUESTS = 4, RESET_HOUR = 4, ALL_ON_MONDAY = 4;

    /** The seat in the room for invited characters. */
    private static final int INVITED_PLACE = 10;

    /** Where the player comes in there; the room is far away from the tavern in the same scene. */
    private static final Position ROOM = new Position(-1008.1f, 4.917f, -10.157f),
            ROOM_ROTATION = new Position(0, 30, 0);

    /** The board for invitations and the quest step that opens it. */
    private static final int BOARD = 1001, BOARD_GROUP = 201076001, BOARD_QUEST = 7066518;

    /** What the client was last told about the tavern; the scene is part of it. */
    private static final Map<Player, List<Object>> TOLD = new ConcurrentHashMap<>();

    /** Whom the player invited, until the logout. */
    private static final Map<Player, Invited> INVITED = new ConcurrentHashMap<>();

    /**
     * Until when another invitation of a player is ignored. The button stays active until the client
     * gets its answer, and it often sends the same invitation again right after that.
     */
    private static final Map<Player, Long> BUSY = new ConcurrentHashMap<>();

    /** The longest way into the room, and the time for a repeated invitation. */
    private static final long WAY = 35_000, REPEATED = 3_000;

    record Invited(int character, int level) {}

    private GcgTavern() {}

    // --- the week --------------------------------------------------------------------------

    static LocalDate mondayOf(LocalDateTime now) {
        return now.minusHours(RESET_HOUR)
                .toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static int secondsOf(LocalDate day) {
        return (int) day.atTime(RESET_HOUR, 0).atZone(ServerClock.zone()).toEpochSecond();
    }

    private static int secondsOf(LocalDateTime time) {
        return (int) time.atZone(ServerClock.zone()).toEpochSecond();
    }

    /** Whether the record is from an earlier week; then new guests come. */
    static boolean refresh(GcgRecord record, LocalDateTime now, RandomGenerator random) {
        var monday = mondayOf(now);
        if (record.week == monday.toEpochDay()) return false;
        var before = record.guests.stream().map(guest -> guest.id).toList();
        record.week = monday.toEpochDay();
        record.guests.clear();
        record.weekRewards.clear();
        var possible = new ArrayList<Integer>();
        for (var guest : GameData.getGcgWeekLevelDataMap().values()) {
            if (guest.getOpenGcgLevel() <= record.level && !before.contains(guest.getId()))
                possible.add(guest.getId());
        }
        Collections.shuffle(possible, Random.from(random));
        record.weekLevel = record.level;
        for (int i = 0; i < Math.min(GUESTS, possible.size()); i++) {
            var guest = new Guest();
            guest.id = possible.get(i);
            guest.since = secondsOf(record.level < ALL_ON_MONDAY ? monday.plusDays(i) : monday);
            record.guests.add(guest);
        }
        return true;
    }

    private static List<Guest> present(GcgRecord record, LocalDateTime now) {
        int seconds = secondsOf(now);
        return record.guests.stream().filter(guest -> guest.since <= seconds).toList();
    }

    // --- what can be played ----------------------------------------------------------------

    static boolean isPlayedThere(GCGLevelType type) {
        return switch (type) {
            case GCG_LEVEL_TYPE_CONST,
                    GCG_LEVEL_TYPE_WEEK,
                    GCG_LEVEL_TYPE_BOSS,
                    GCG_LEVEL_TYPE_CHARACTER -> true;
            default -> false;
        };
    }

    /** The game a player may play there, or 0. */
    static int levelOf(Player player, GCGLevelType type, int configId, int levelId) {
        var record = GcgCollection.of(player);
        switch (type) {
            case GCG_LEVEL_TYPE_CONST -> {
                var npc = GameData.getGcgConstNpcDataMap().get(configId);
                return npc == null ? 0 : npc.getLevelId();
            }
            case GCG_LEVEL_TYPE_WEEK -> {
                return present(record, LocalDateTime.now(ServerClock.zone())).stream()
                        .filter(guest -> guest.id == configId)
                        .map(guest -> GameData.getGcgWeekLevelDataMap().get(guest.id))
                        .filter(Objects::nonNull)
                        .mapToInt(guest -> guest.levelFor(record.level))
                        .findFirst()
                        .orElse(0);
            }
            case GCG_LEVEL_TYPE_BOSS -> {
                var cat = GameData.getGcgBossLevelDataMap().get(configId);
                return cat != null && levels(record, cat).contains(levelId) ? levelId : 0;
            }
            case GCG_LEVEL_TYPE_CHARACTER -> {
                var invited = INVITED.get(player);
                return invited != null && invited.character == configId ? invited.level : 0;
            }
            default -> {
                return 0;
            }
        }
    }

    /** Whether the player's level and earlier goals open a game. */
    static boolean isOpen(GcgRecord record, int level) {
        var game = GameData.getGcgGameRewardDataMap().get(level);
        if (game == null) return false;
        if (game.getCondList() == null) return true;
        for (var condition : game.getCondList()) {
            if (condition.getType() == null) continue;
            var params = condition.getParamList();
            switch (condition.getType()) {
                case "GCG_LEVEL" -> {
                    if (record.level < params.get(0)) return false;
                }
                case "FINISH_LEVEL_CHALLENGE" -> {
                    long reached =
                            record.goals.stream()
                                    .filter(goal -> goal / 1000 == params.get(0))
                                    .count();
                    if (reached < params.get(1)) return false;
                }
                default -> {
                    return false;
                }
            }
        }
        return true;
    }

    private static List<Integer> levels(GcgRecord record, GcgBossLevelData cat) {
        if (record.level < cat.getUnlockParam()) return List.of();
        return openOf(record, cat.getNormalLevelId(), cat.getHardLevelId());
    }

    static List<Integer> levels(GcgRecord record, GcgCharacterLevelData character) {
        if (character.isNeedUnlock() && !record.invitable.contains(character.getId()))
            return List.of();
        // The board looks for the game at the player's own level; without it a character stays locked.
        var normal =
                character.getNormalLevelList().stream()
                        .filter(difficulty -> difficulty.getGcgLevel() <= record.level)
                        .mapToInt(GcgCharacterLevelData.Difficulty::getLevelId);
        return openOf(
                record,
                java.util.stream.IntStream.concat(
                                java.util.stream.IntStream.of(character.getNormalLevelId()),
                                java.util.stream.IntStream.concat(
                                        normal,
                                        java.util.stream.IntStream.of(character.getHardLevelId())))
                        .distinct()
                        .toArray());
    }

    private static List<Integer> openOf(GcgRecord record, int... levels) {
        return Arrays.stream(levels).filter(level -> isOpen(record, level)).boxed().toList();
    }

    static List<GCGBossChallengeData> cats(Player player) {
        var record = GcgCollection.of(player);
        return GameData.getGcgBossLevelDataMap().values().stream()
                .filter(cat -> record.level >= cat.getUnlockParam())
                .map(
                        cat ->
                                GCGBossChallengeData.newBuilder()
                                        .setId(cat.getId())
                                        .addAllUnlockLevelIdList(levels(record, cat))
                                        .build())
                .toList();
    }

    /** The game whose goals count for a game: an invited character has them only once. */
    static int goalsOf(int level) {
        for (var character : GameData.getGcgCharacterLevelDataMap().values()) {
            if (character.isNormal(level)) return character.getNormalLevelId();
        }
        return level;
    }

    // --- winning ---------------------------------------------------------------------------

    /** The level at the reset, which decides about the rewards of the whole week. */
    private static int weekLevel(GcgRecord record) {
        return record.weekLevel > 0 ? record.weekLevel : record.level;
    }

    /** What a guest brings a player, never more than the limit of the week. */
    static Map<Integer, Integer> rewards(GcgRecord record) {
        GcgWeekRewardData best = null;
        for (var row : GameData.getGcgWeekRewardDataMap().values()) {
            if (row.getGcgLevel() <= weekLevel(record)
                    && (best == null || row.getGcgLevel() > best.getGcgLevel())) best = row;
        }
        var result = new LinkedHashMap<Integer, Integer>();
        if (best == null) return result;
        for (var reward : best.getRewardList()) {
            if (reward.getItemId() <= 0) continue;
            int left = reward.getWeekLimit() - record.weekRewards.getOrDefault(reward.getItemId(), 0);
            int count = Math.min(reward.getGuestCount(), left);
            if (count > 0) result.put(reward.getItemId(), count);
        }
        return result;
    }

    static void onWon(Player player, GcgSystem.Level level, GCGSettleNotify.Builder result) {
        if (level.type() == GCGLevelType.GCG_LEVEL_TYPE_WEEK) {
            var won = new LinkedHashMap<Integer, Integer>();
            var beaten = new boolean[1];
            GcgCollection.change(
                    player,
                    record -> {
                        for (var guest : record.guests) {
                            if (guest.id != level.configId() || guest.beaten) continue;
                            guest.beaten = true;
                            record.guestsBeaten++;
                            beaten[0] = true;
                            won.putAll(rewards(record));
                            won.forEach(
                                    (item, count) ->
                                            record.weekRewards.merge(item, count, Integer::sum));
                        }
                    });
            if (beaten[0])
                emu.grasscutter.game.battlepass.BattlePassSystem.count(
                        player,
                        emu.grasscutter.game.props.WatcherTriggerType
                                .TRIGGER_GCG_FINISH_OPTIONAL_WEEK_CHALLENGE,
                        0,
                        1);
            if (won.isEmpty()) return;
            var items = new ArrayList<GameItem>();
            won.forEach(
                    (item, count) -> {
                        items.add(new GameItem(item, count));
                        result.addRewardItemList(
                                ItemParam.newBuilder().setItemId(item).setCount(count));
                    });
            player.getInventory().addItems(items, ActionReason.PlayerUpgradeReward);
        }
        if (level.type() == GCGLevelType.GCG_LEVEL_TYPE_CHARACTER) sendCharacters(player);
    }

    // --- inviting --------------------------------------------------------------------------

    static void invite(Player player, GCGTCInviteReq request) {
        // A second change of rooms on top of the first one would get in the way of the duel later.
        if (System.currentTimeMillis() < BUSY.getOrDefault(player, 0L)) return;
        var character = GameData.getGcgCharacterLevelDataMap().get(request.getCharacterId());
        int error = 0;
        if (character == null) error = Retcode.RET_GCG_OPERATION_PARAM_ERROR_VALUE;
        else if (player.getSceneId() != SCENE) error = Retcode.RET_GCG_NOT_IN_TAVERN_VALUE;
        else {
            boolean unpaid =
                    character.isNeedUnlock()
                            && !GcgCollection.of(player).invitable.contains(character.getId());
            if (unpaid
                    && !player.getInventory()
                            .payItem(character.getCostItemId(), character.getCostCount())) {
                error = Retcode.RET_ITEM_COUNT_NOT_ENOUGH_VALUE;
            } else if (unpaid) {
                GcgCollection.change(player, record -> record.invitable.add(character.getId()));
                GcgSystem.send(
                        player,
                        PacketOpcodes.GCGTCTavernChallengeUpdateNotify,
                        GCGTCTavernChallengeUpdateNotify.newBuilder()
                                .setTavernChallenge(toProto(GcgCollection.of(player), character))
                                .build());
            }
        }
        int level = 0;
        if (error == 0) {
            var record = GcgCollection.of(player);
            level =
                    request.getLevelId() == character.getHardLevelId()
                            ? character.getHardLevelId()
                            : character.levelFor(record.level);
            if (level == character.getHardLevelId() && !isOpen(record, level))
                error = Retcode.RET_GCG_WORLD_LEVEL_LOCKED_VALUE;
        }
        if (error == 0) {
            INVITED.put(player, new Invited(character.getId(), level));
            // The client begins the talk with the answer, and while it talks it does not change rooms.
            // So the way into the room, which is up to the server, comes first.
            BUSY.put(player, System.currentTimeMillis() + WAY);
            // There is a board in the room too, for the next guest.
            if (player.getPosition().computeDistance(ROOM) > 100 && enterRoom(player)) {
                answerInside(player, character.getId(), 30);
                return;
            }
        }
        answer(player, request.getCharacterId(), error);
    }

    private static boolean enterRoom(Player player) {
        return player.getWorld()
                .transferPlayerToScene(
                        player,
                        TeleportProperties.builder()
                                .sceneId(SCENE)
                                .teleportType(TeleportType.INTERNAL)
                                .enterReason(EnterReason.TransPoint)
                                .enterType(EnterType.EnterType_ENTER_GOTO)
                                .teleportTo(ROOM.clone())
                                .teleportRot(ROOM_ROTATION.clone())
                                .build());
    }

    private static void answerInside(Player player, int character, int tries) {
        player.getServer()
                .getScheduler()
                .scheduleDelayedTask(
                        () -> {
                            if (!player.isOnline() || player.getSceneId() != SCENE) {
                                BUSY.remove(player);
                                return;
                            }
                            if (player.getSceneLoadState() != SceneLoadState.LOADED && tries > 0) {
                                answerInside(player, character, tries - 1);
                                return;
                            }
                            answer(player, character, 0);
                        },
                        1);
    }

    private static void answer(Player player, int character, int error) {
        if (error == 0) {
            BUSY.put(player, System.currentTimeMillis() + REPEATED);
            sendInvited(player, false);
            sendNpcs(player);
        }
        GcgSystem.send(
                player,
                PacketOpcodes.GCGTCInviteRsp,
                GCGTCInviteRsp.newBuilder().setCharacterId(character).setRetcode(error).build());
    }

    /** Who waits in the room; what they say after a duel depends on how the last one ended. */
    private static void sendInvited(Player player, boolean won) {
        var invited = INVITED.get(player);
        if (invited == null) return;
        var character = GameData.getGcgCharacterLevelDataMap().get(invited.character);
        if (character == null) return;
        GcgSystem.send(
                player,
                PacketOpcodes.GCGTCTavernInfoNotify,
                GCGTCTavernInfoNotify.newBuilder()
                        .setCharacterId(character.getId())
                        .setAvatarId(character.getAvatarId())
                        .setLevelId(invited.level)
                        .setPointId(INVITED_PLACE)
                        .setIsLastDuelWin(won)
                        .build());
    }

    static void onEnd(Player player, GcgSystem.Level level, boolean won) {
        if (level.type() == GCGLevelType.GCG_LEVEL_TYPE_CHARACTER) sendInvited(player, won);
    }

    private static GCGTCTavernChallengeData toProto(
            GcgRecord record, GcgCharacterLevelData character) {
        return GCGTCTavernChallengeData.newBuilder()
                .setCharacterId(character.getId())
                .addAllUnlockLevelIdList(levels(record, character))
                .build();
    }

    private static void sendCharacters(Player player) {
        var record = GcgCollection.of(player);
        var message = GCGTCTavernChallengeDataNotify.newBuilder();
        for (var character : GameData.getGcgCharacterLevelDataMap().values()) {
            if (!levels(record, character).isEmpty())
                message.addTavernChallengeList(toProto(record, character));
        }
        GcgSystem.send(player, PacketOpcodes.GCGTCTavernChallengeDataNotify, message.build());
    }

    // --- telling the client ----------------------------------------------------------------

    /** Looks whether the client has to hear something new; usually it does not. */
    static void onTick(Player player) {
        var now = LocalDateTime.now(ServerClock.zone());
        var record = GcgCollection.of(player);
        if (record.week != mondayOf(now).toEpochDay()) {
            GcgCollection.change(
                    player, changed -> refresh(changed, now, new SplittableRandom()));
            record = GcgCollection.of(player);
        }
        var state = new ArrayList<Object>();
        // The tavern has to be told again every time somebody enters it, and only once it is there: the
        // client forgets what it hears while it still loads.
        state.add(player.getSceneId() == SCENE && player.getSceneLoadState() == SceneLoadState.LOADED);
        state.add(record.week);
        state.add(record.level);
        present(record, now).forEach(guest -> state.add(guest.id * 10 + (guest.beaten ? 1 : 0)));
        if (state.get(0).equals(true)) openBoard(player);
        var before = TOLD.get(player);
        if (state.equals(before)) return;
        TOLD.put(player, state);
        sendWeek(player, record, now, before != null && before.size() < state.size());
        if (before == null || !before.get(2).equals(record.level)) sendCharacters(player);
        sendNpcs(player);
    }

    /**
     * The board for invitations. Its script only opens it at the moment the quest ends, so it would
     * stay locked for everybody who was somewhere else then.
     */
    private static void openBoard(Player player) {
        var quest = player.getQuestManager().getQuestById(BOARD_QUEST);
        if (quest == null || quest.getState() != QuestState.QUEST_STATE_FINISHED) return;
        if (player.getScene().getEntityByConfigId(BOARD, BOARD_GROUP) instanceof EntityGadget board
                && board.getState() != 0) board.updateState(0);
    }

    static void onLogout(Player player) {
        TOLD.remove(player);
        INVITED.remove(player);
        BUSY.remove(player);
    }

    private static void sendWeek(
            Player player, GcgRecord record, LocalDateTime now, boolean somebodyCame) {
        var message =
                GCGWeekChallengeInfoNotify.newBuilder()
                        .setRewardLevel(weekLevel(record))
                        .setIsNotifyNpcChange(somebodyCame);
        for (var guest : record.guests) {
            var data = GameData.getGcgWeekLevelDataMap().get(guest.id);
            if (data == null) continue;
            message.addChallengeInfoList(
                    GCGWeekChallengeInfo.newBuilder()
                            .setNpcId(data.getId())
                            // A guest with a time counts as not there yet.
                            .setUnlockTime(guest.since > secondsOf(now) ? guest.since : 0)
                            .setIsFinished(guest.beaten));
        }
        record.weekRewards.forEach(
                (item, count) ->
                        message.addTakenRewardList(
                                ItemParam.newBuilder().setItemId(item).setCount(count)));
        message.setNextRefreshTime(secondsOf(mondayOf(now).plusWeeks(1)));
        GcgSystem.send(player, PacketOpcodes.GCGWeekChallengeInfoNotify, message.build());
    }

    private static GCGTavernNpcInfo npc(int id, int level, int place) {
        return GCGTavernNpcInfo.newBuilder()
                .setId(id)
                .setLevelId(level)
                .setScenePointId(place)
                .build();
    }

    static GCGTavernNpcInfoNotify.Builder seats(GcgRecord record, LocalDateTime now) {
        var message = GCGTavernNpcInfoNotify.newBuilder();
        var seatings = List.copyOf(GameData.getGcgSceneDistributionDataMap().values());
        if (seatings.isEmpty()) return message;
        var seating = seatings.get((int) Math.floorMod(record.week / 7, (long) seatings.size()));
        var guests = present(record, now);
        for (int i = 0; i < Math.min(guests.size(), seating.getGuestPlaces().size()); i++) {
            var data = GameData.getGcgWeekLevelDataMap().get(guests.get(i).id);
            if (data == null) continue;
            message.addWeekNpcList(
                    npc(
                            data.getId(),
                            data.levelFor(record.level),
                            seating.getGuestPlaces().get(i)));
        }
        var regulars = List.copyOf(GameData.getGcgConstNpcDataMap().values());
        for (int i = 0; i < Math.min(regulars.size(), seating.getRegularPlaces().size()); i++) {
            var data = regulars.get((int) ((i + record.week / 7) % regulars.size()));
            message.addConstNpcList(
                    npc(data.getId(), data.getLevelId(), seating.getRegularPlaces().get(i)));
        }
        return message;
    }

    private static void sendNpcs(Player player) {
        var message = seats(GcgCollection.of(player), LocalDateTime.now(ServerClock.zone()));
        var invited = INVITED.get(player);
        if (invited != null)
            message.setCharacterNpc(npc(invited.character, invited.level, INVITED_PLACE));
        GcgSystem.send(player, PacketOpcodes.GCGTavernNpcInfoNotify, message.build());
    }
}
