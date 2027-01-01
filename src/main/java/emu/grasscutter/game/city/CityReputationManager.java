package emu.grasscutter.game.city;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.*;
import emu.grasscutter.game.inventory.GameItem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.game.quest.AvatarEnhanceQuests;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.AcceptCityReputationRequestRspOuterClass.AcceptCityReputationRequestRsp;
import emu.grasscutter.net.proto.CancelCityReputationRequestRspOuterClass.CancelCityReputationRequestRsp;
import emu.grasscutter.net.proto.CityReputationDataNotifyOuterClass.*;
import emu.grasscutter.net.proto.CityReputationInfoOuterClass.*;
import emu.grasscutter.net.proto.CityReputationLevelupNotifyOuterClass.CityReputationLevelupNotify;
import emu.grasscutter.net.proto.RetcodeOuterClass.Retcode;
import emu.grasscutter.utils.ServerClock;
import java.time.*;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.function.IntUnaryOperator;

/**
 * City reputation: points from finished quest lines, exploration, requests and {@link Bounties},
 * levels and their rewards.
 */
public final class CityReputationManager {
    private static final int REQUEST_LEVEL = 2;
    private static final int BOUNTY_LEVEL = 2;

    /** Requests of the cities and deliveries to the tribes together. */
    static final int WEEKLY_REQUESTS = 3;

    private final Player player;

    public CityReputationManager(Player player) {
        this.player = player;
    }

    public static boolean hasReputation(int cityId) {
        return GameData.getReputationCityDataMap().containsKey(cityId);
    }

    private CityReputationData data(int cityId) {
        if (player.getCityReputation() == null) player.setCityReputation(new HashMap<>());
        return player.getCityReputation().computeIfAbsent(cityId, id -> new CityReputationData());
    }

    /** The level reached in a city, 0 for a city without reputation. */
    public int level(int cityId) {
        return hasReputation(cityId) ? data(cityId).getLevel() : 0;
    }

    public void sendLevels() {
        var notify = CityReputationDataNotify.newBuilder();
        for (int cityId : GameData.getReputationCityDataMap().keySet()) {
            notify.addSimpleInfoList(
                    CityReputationSimpleInfo.newBuilder()
                            .setCityId(cityId)
                            .setLevel(data(cityId).getLevel()));
        }
        send(PacketOpcodes.CityReputationDataNotify, notify.build());
    }

    public CityReputationInfo info(int cityId) {
        var data = data(cityId);
        return CityReputationInfo.newBuilder()
                .setLevel(data.getLevel())
                .setExp(data.getExp())
                .addAllTakenLevelRewardList(data.getTakenLevels())
                .setQuestInfo(
                        CityReputationQuestInfo.newBuilder()
                                .setIsOpen(true)
                                .addAllTakenParentQuestRewardList(data.getTakenQuests())
                                .addAllFinishedParentQuestList(finishedQuests(cityId)))
                .setHuntInfo(huntInfo(cityId, data))
                .setRequestInfo(requestInfo(cityId, data))
                .setTotalAcceptRequestNum(acceptedThisWeek())
                .setNextRefreshTime((int) nextWeek(ZonedDateTime.now(ServerClock.zone())).toEpochSecond())
                .setExploreInfo(exploreInfo(cityId, data))
                .build();
    }

    private CityReputationHuntInfo.Builder huntInfo(int cityId, CityReputationData data) {
        var bounties = new Bounties(player);
        return CityReputationHuntInfo.newBuilder()
                .setIsOpen(data.getLevel() >= BOUNTY_LEVEL)
                .setCurWeekFinishNum(bounties.finishedThisWeek())
                .setHasReward(bounties.hasReward(cityId));
    }

    private CityReputationExploreInfo.Builder exploreInfo(int cityId, CityReputationData data) {
        var areas = GameData.getReputationCityDataMap().get(cityId).getExploreAreaVec();
        if (!Exploration.isKnown(areas)) return CityReputationExploreInfo.newBuilder();
        return CityReputationExploreInfo.newBuilder()
                .setIsOpen(true)
                .setExplorePercent(Exploration.percent(Exploration.found(player), areas))
                .addAllTakenExploreRewardList(data.getTakenExplores());
    }

    /** The items for the reached shares among the given ones, or an empty list. */
    public List<GameItem> takeExploreRewards(int cityId, Collection<Integer> exploreIds) {
        if (!hasReputation(cityId)) return List.of();
        var data = data(cityId);
        int percent =
                Exploration.percent(
                        Exploration.found(player),
                        GameData.getReputationCityDataMap().get(cityId).getExploreAreaVec());
        var open = exploreIds.stream()
                .distinct()
                .map(id -> GameData.getReputationExploreDataMap().get((int) id))
                .filter(e -> e != null && e.getCityId() == cityId)
                .filter(e -> !data.getTakenExplores().contains(e.getExploreId()))
                .filter(e -> e.getExploreProgress() <= percent)
                .toList();
        var items = give(
                open.stream().map(ReputationExploreData::getRewardId).toList(),
                ActionReason.CityReputationQuest);
        if (!items.isEmpty()) {
            open.forEach(e -> data.getTakenExplores().add(e.getExploreId()));
            player.save();
        }
        return items;
    }

    private CityReputationRequestInfo.Builder requestInfo(int cityId, CityReputationData data) {
        var info = CityReputationRequestInfo.newBuilder();
        if (data.getLevel() < REQUEST_LEVEL) return info;
        refreshRequests(cityId, data);
        for (int id : data.getRequests()) {
            var request = GameData.getReputationRequestDataMap().get(id);
            if (request == null) continue;
            boolean finished = data.getFinishedRequests().contains(id);
            var entry =
                    CityReputationRequestInfo.RequestInfo.newBuilder()
                            .setRequestId(id)
                            .setIsTakenReward(finished);
            // The client takes a request with a quest for an accepted one.
            if (finished || data.getAcceptedRequests().contains(id))
                entry.setQuestId(request.getQuestId());
            info.addRequestInfoList(entry);
        }
        return info.setIsOpen(true);
    }

    /** Offers new requests once a week. Accepted ones stay until they are finished. */
    private void refreshRequests(int cityId, CityReputationData data) {
        long week = nextWeek(ZonedDateTime.now(ServerClock.zone())).minusWeeks(1).toEpochSecond();
        if (data.getRequestWeek() == week && !data.getRequests().isEmpty()) return;
        var level = GameData.getReputationLevelDataMap().get((cityId << 8) + data.getLevel());
        if (level == null) return;
        var ids = new ArrayList<Integer>();
        for (var request : GameData.getReputationRequestDataMap().values())
            if (request.getGroupId() == level.getRequestGroupId()
                    && !data.getAcceptedRequests().contains(request.getRequestId())
                    && AvatarEnhanceQuests.canFinish(request.getQuestId()))
                ids.add(request.getRequestId());
        Collections.shuffle(ids);
        var requests = new ArrayList<>(data.getAcceptedRequests());
        for (int id : ids) if (requests.size() < level.getRequestNum()) requests.add(id);
        data.setRequests(requests);
        data.setFinishedRequests(new TreeSet<>());
        data.setRequestWeek(week);
        player.save();
    }

    /** The next Monday, 4 o'clock, after the given time. */
    static ZonedDateTime nextWeek(ZonedDateTime now) {
        var monday = now.with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY))
                .with(LocalTime.of(4, 0));
        return monday.isAfter(now) ? monday : monday.plusWeeks(1);
    }

    /** The weekly limit counts the requests of all cities. */
    int acceptedThisWeek() {
        return GameData.getReputationCityDataMap().keySet().stream()
                .map(this::data)
                .mapToInt(d -> d.getAcceptedRequests().size() + d.getFinishedRequests().size())
                .sum();
    }

    /**
     * The client sends one message to accept a request and one to give it up. The protocol data
     * does not tell which is which, but a request that is accepted can only be given up.
     */
    public void acceptOrCancel(int cityId, int requestId, int opcode) {
        boolean cancel =
                hasReputation(cityId) && data(cityId).getAcceptedRequests().contains(requestId);
        boolean done = cancel ? cancel(cityId, requestId) : accept(cityId, requestId);
        Grasscutter.getLogger()
                .debug(
                        "Reputation request {} of city {}: {} by {}, done={}",
                        requestId,
                        cityId,
                        cancel ? "cancel" : "accept",
                        opcode,
                        done);
        int retcode = done ? 0 : Retcode.RET_FAIL_VALUE;
        if (cancel) {
            send(
                    PacketOpcodes.CancelCityReputationRequestRsp,
                    CancelCityReputationRequestRsp.newBuilder()
                            .setCityId(cityId)
                            .setRequestId(requestId)
                            .setRetcode(retcode)
                            .build());
        } else {
            send(
                    PacketOpcodes.AcceptCityReputationRequestRsp,
                    AcceptCityReputationRequestRsp.newBuilder()
                            .setCityId(cityId)
                            .setRequestId(requestId)
                            .setRetcode(retcode)
                            .build());
        }
    }

    private boolean accept(int cityId, int requestId) {
        var request = GameData.getReputationRequestDataMap().get(requestId);
        if (request == null || !hasReputation(cityId)) return false;
        var data = data(cityId);
        var level = GameData.getReputationLevelDataMap().get((cityId << 8) + data.getLevel());
        if (level == null
                || !data.getRequests().contains(requestId)
                || data.getFinishedRequests().contains(requestId)
                || acceptedThisWeek() + TribalReputationManager.donationsThisWeek(player)
                        >= level.getRequestAcceptNum()) return false;
        var quests = player.getQuestManager();
        quests.removeMainQuest(mainQuest(request));
        if (quests.addQuest(request.getQuestId()) == null) return false;
        data.getAcceptedRequests().add(requestId);
        player.save();
        return true;
    }

    private boolean cancel(int cityId, int requestId) {
        player.getQuestManager()
                .removeMainQuest(
                        mainQuest(GameData.getReputationRequestDataMap().get(requestId)));
        data(cityId).getAcceptedRequests().remove(requestId);
        player.save();
        return true;
    }

    private static int mainQuest(ReputationRequestData request) {
        return GameData.getQuestDataMap().get(request.getQuestId()).getMainId();
    }

    /** Pays out an accepted request when its quest is done. */
    public void onQuestFinished(int parentQuestId) {
        if (player.getCityReputation() == null) return;
        for (var data : player.getCityReputation().values()) {
            for (int id : List.copyOf(data.getAcceptedRequests())) {
                var request = GameData.getReputationRequestDataMap().get(id);
                if (request == null || mainQuest(request) != parentQuestId) continue;
                data.getAcceptedRequests().remove(id);
                data.getFinishedRequests().add(id);
                give(List.of(request.getRewardId()), ActionReason.CityReputationRequest);
                emu.grasscutter.game.battlepass.BattlePassSystem.count(
                        player,
                        emu.grasscutter.game.props.WatcherTriggerType
                                .TRIGGER_CITY_REPUTATION_FINISH_REQUEST,
                        0,
                        1);
                player.save();
            }
        }
    }

    private List<Integer> finishedQuests(int cityId) {
        return GameData.getReputationQuestDataMap().values().stream()
                .filter(q -> q.getCityId() == cityId)
                .map(ReputationQuestData::getParentQuestId)
                .filter(this::isFinished)
                .sorted()
                .toList();
    }

    private boolean isFinished(int parentQuestId) {
        var quest = player.getQuestManager().getMainQuestById(parentQuestId);
        return quest != null && quest.isFinished();
    }

    /** Points arrive as the city's virtual item. */
    public boolean addPoints(int itemId, int count) {
        for (var city : GameData.getReputationCityDataMap().values()) {
            if (city.getVirtualItemId() != itemId) continue;
            int cityId = city.getCityId();
            var data = data(cityId);
            int before = data.getLevel();
            addPoints(data, count, level -> pointsForNext(cityId, level));
            for (int level = before + 1; level <= data.getLevel(); level++) {
                send(
                        PacketOpcodes.CityReputationLevelupNotify,
                        CityReputationLevelupNotify.newBuilder()
                                .setCityId(cityId)
                                .setLevel(level)
                                .build());
            }
            if (data.getLevel() > before) player.getProgressManager().tryUnlockOpenStates();
            return true;
        }
        return false;
    }

    private static int pointsForNext(int cityId, int level) {
        var row = GameData.getReputationLevelDataMap().get((cityId << 8) + level);
        return row == null ? 0 : row.getNextLevelExp();
    }

    /** Raises the level as often as the points allow; the last level collects none. */
    static void addPoints(CityReputationData data, int count, IntUnaryOperator pointsForNext) {
        int exp = data.getExp() + Math.max(0, count);
        int need = pointsForNext.applyAsInt(data.getLevel());
        while (need > 0 && exp >= need) {
            exp -= need;
            data.setLevel(data.getLevel() + 1);
            need = pointsForNext.applyAsInt(data.getLevel());
        }
        data.setExp(need > 0 ? exp : 0);
    }

    /** The items of the level's reward, or an empty list if there is nothing to take. */
    public List<GameItem> takeLevelReward(int cityId, int level) {
        if (!hasReputation(cityId)) return List.of();
        var row = GameData.getReputationLevelDataMap().get((cityId << 8) + level);
        var data = data(cityId);
        if (row == null || level > data.getLevel() || data.getTakenLevels().contains(level))
            return List.of();
        var items = give(List.of(row.getRewardId()), ActionReason.CityReputationLevel);
        if (!items.isEmpty()) {
            data.getTakenLevels().add(level);
            player.save();
        }
        return items;
    }

    /** The items for the finished quest lines among the given ones, or an empty list. */
    public List<GameItem> takeQuestRewards(int cityId, Collection<Integer> parentQuests) {
        if (!hasReputation(cityId)) return List.of();
        var data = data(cityId);
        var open = parentQuests.stream()
                .distinct()
                .map(id -> GameData.getReputationQuestDataMap().get((int) id))
                .filter(q -> q != null && q.getCityId() == cityId)
                .filter(q -> !data.getTakenQuests().contains(q.getParentQuestId()))
                .filter(q -> isFinished(q.getParentQuestId()))
                .toList();
        var items = give(
                open.stream().map(ReputationQuestData::getRewardId).toList(),
                ActionReason.CityReputationQuest);
        if (!items.isEmpty()) {
            open.forEach(q -> data.getTakenQuests().add(q.getParentQuestId()));
            player.save();
        }
        return items;
    }

    private List<GameItem> give(List<Integer> rewardIds, ActionReason reason) {
        return give(player, rewardIds, reason);
    }

    static List<GameItem> give(Player player, List<Integer> rewardIds, ActionReason reason) {
        var counts = new TreeMap<Integer, Integer>();
        for (int id : rewardIds) {
            var reward = GameData.getRewardDataMap().get(id);
            if (reward == null) continue;
            for (var item : reward.getAllRewardItems())
                counts.merge(item.getId(), item.getCount(), Integer::sum);
        }
        var items = new ArrayList<GameItem>();
        counts.forEach((id, count) -> items.add(new GameItem(id, count)));
        if (items.isEmpty() || !player.getInventory().addItems(items, reason).allAccepted())
            return List.of();
        return items;
    }

    private void send(int opcode, com.google.protobuf.GeneratedMessage message) {
        var packet = new BasePacket(opcode);
        packet.setData(message.toByteArray());
        player.sendPacket(packet);
    }
}
