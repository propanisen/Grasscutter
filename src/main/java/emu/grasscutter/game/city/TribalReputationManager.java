package emu.grasscutter.game.city;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.*;
import emu.grasscutter.game.inventory.GameItem;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.ActionReason;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetCityReputationDonationInfoRspOuterClass.*;
import emu.grasscutter.net.proto.GetCityTribalReputationInfoRspOuterClass.GetCityTribalReputationInfoRsp;
import emu.grasscutter.net.proto.TribalReputationDataNotifyOuterClass.TribalReputationDataNotify;
import emu.grasscutter.net.proto.TribalReputationExpNotifyOuterClass.TribalReputationExpNotify;
import emu.grasscutter.net.proto.TribalReputationInfoOuterClass.*;
import emu.grasscutter.utils.*;
import java.util.*;

/**
 * The reputation of Natlan's tribes: points from finished quest lines, exploration, deliveries and
 * {@link TribalBounties}, levels and their rewards.
 */
public final class TribalReputationManager {
    /** Bounties and deliveries open at this level. */
    private static final int OPEN_LEVEL = 1;

    private final Player player;

    public TribalReputationManager(Player player) {
        this.player = player;
    }

    public static boolean hasReputation(int tribeId) {
        return GameData.getTribalReputationDataMap().containsKey(tribeId);
    }

    private CityReputationData data(int tribeId) {
        if (player.getTribalReputation() == null) player.setTribalReputation(new HashMap<>());
        return countFromZero(
                player.getTribalReputation()
                        .computeIfAbsent(tribeId, id -> new CityReputationData()));
    }

    /** New data and saves from before start one level too high. */
    static CityReputationData countFromZero(CityReputationData data) {
        if (data.isCountedFromZero()) return data;
        data.setCountedFromZero(true);
        data.setLevel(Math.max(0, data.getLevel() - 1));
        var taken = new TreeSet<Integer>();
        for (int level : data.getTakenLevels()) if (level > 1) taken.add(level - 1);
        data.setTakenLevels(taken);
        return data;
    }

    /** The levels of a tribe in their order: the first one is level 0. */
    static List<TribalReputationLevelData> levels(int tribeId) {
        return GameData.getTribalReputationLevelDataMap().values().stream()
                .filter(l -> l.getTribeId() == tribeId)
                .sorted(Comparator.comparingInt(TribalReputationLevelData::getId))
                .toList();
    }

    /** The level's row, or null if the tribe has no such level. */
    static TribalReputationLevelData level(int tribeId, int level) {
        var levels = levels(tribeId);
        return level < 0 || level >= levels.size() ? null : levels.get(level);
    }

    private static int maxLevel(int tribeId) {
        return levels(tribeId).size() - 1;
    }

    /** How many tribes of this city are at their last level. */
    public int finishedTribes(int cityId) {
        return (int) tribes(cityId).stream()
                .filter(id -> data(id).getLevel() >= maxLevel(id))
                .count();
    }

    private static List<Integer> tribes(int cityId) {
        return GameData.getTribalReputationDataMap().values().stream()
                .filter(t -> t.getCityId() == cityId)
                .map(TribalReputationData::getTribeId)
                .sorted()
                .toList();
    }

    private TribalReputationSimpleInfo simpleInfo(int tribeId) {
        return TribalReputationSimpleInfo.newBuilder()
                .setTribeId(tribeId)
                .setLevel(data(tribeId).getLevel())
                .setMaxLevel(maxLevel(tribeId))
                .setIsOpen(true)
                .build();
    }

    public void sendLevels() {
        var notify = TribalReputationDataNotify.newBuilder();
        for (int tribeId : new TreeSet<>(GameData.getTribalReputationDataMap().keySet()))
            notify.addBriefInfoList(simpleInfo(tribeId));
        send(PacketOpcodes.TribalReputationDataNotify, notify.build());
    }

    public void sendCityInfo(int cityId) {
        var rsp = GetCityTribalReputationInfoRsp.newBuilder().setCityId(cityId);
        for (int tribeId : tribes(cityId)) rsp.addTribeInfoList(simpleInfo(tribeId));
        rsp.addAllTakenTotalRewardList(takenTotals());
        send(PacketOpcodes.GetCityTribalReputationInfoRsp, rsp.build());
    }

    public TribalReputationInfo info(int tribeId) {
        var data = data(tribeId);
        var finished =
                GameData.getTribalReputationQuestDataMap().values().stream()
                        .filter(q -> q.getTribeId() == tribeId)
                        .map(TribalReputationQuestData::getParentQuestId)
                        .filter(this::isFinished)
                        .sorted()
                        .toList();
        return TribalReputationInfo.newBuilder()
                .setTribeId(tribeId)
                .setLevel(data.getLevel())
                .setMaxLevel(maxLevel(tribeId))
                .setExp(data.getExp())
                .addAllTakenLevelRewardList(data.getTakenLevels())
                .setQuestInfo(
                        TribalReputationQuestInfo.newBuilder()
                                .setIsOpen(true)
                                .addAllFinishedParentQuestList(finished)
                                .addAllTakenParentQuestRewardList(data.getTakenQuests()))
                .setHuntInfo(
                        TribalReputationHuntInfo.newBuilder()
                                .setIsOpen(data.getLevel() >= OPEN_LEVEL)
                                .setCurWeekFinishNum(new Bounties(player).finishedThisWeek()))
                .setDonationInfo(
                        TribalReputationDonationInfo.newBuilder()
                                .setIsOpen(data.getLevel() >= OPEN_LEVEL)
                                .setTotalDonationNum(donations().finished()))
                .setExploreInfo(
                        TribalReputationExploreInfo.newBuilder()
                                .setIsOpen(true)
                                .setExplorePercent(explored(tribeId))
                                .addAllTakenExploreRewardList(data.getTakenExplores()))
                .setTotalAcceptRequestNum(new CityReputationManager(player).acceptedThisWeek())
                .setNextRefreshTime(
                        (int) GameDay.nextWeeklyResetTime(Utils.getCurrentSeconds()))
                .build();
    }

    private boolean isFinished(int parentQuestId) {
        var quest = player.getQuestManager().getMainQuestById(parentQuestId);
        return quest != null && quest.isFinished();
    }

    /** Points arrive as the tribe's virtual item. */
    public boolean addPoints(int itemId, int count) {
        for (var tribe : GameData.getTribalReputationDataMap().values()) {
            if (tribe.getVirtualItemId() != itemId) continue;
            int tribeId = tribe.getTribeId();
            var data = data(tribeId);
            int before = data.getLevel();
            CityReputationManager.addPoints(
                    data,
                    count,
                    level -> {
                        var row = level(tribeId, level);
                        return row == null ? 0 : row.getNextLevelExp();
                    });
            send(
                    PacketOpcodes.TribalReputationExpNotify,
                    TribalReputationExpNotify.newBuilder()
                            .setTribeId(tribeId)
                            .setOldLevel(before)
                            .setLevel(data.getLevel())
                            .setExp(data.getExp())
                            .build());
            if (data.getLevel() > before) player.getProgressManager().tryUnlockOpenStates();
            return true;
        }
        return false;
    }

    /** Gives the reward of a reached level once. */
    public boolean takeLevelReward(int tribeId, int level) {
        var row = level(tribeId, level);
        if (row == null || !hasReputation(tribeId)) return false;
        var data = data(tribeId);
        if (level > data.getLevel() || data.getTakenLevels().contains(level)) return false;
        if (CityReputationManager.give(
                        player, List.of(row.getRewardId()), ActionReason.CityReputationLevel)
                .isEmpty()) return false;
        data.getTakenLevels().add(level);
        player.save();
        return true;
    }

    private int explored(int tribeId) {
        return Exploration.percent(
                Exploration.found(player),
                GameData.getTribalReputationDataMap().get(tribeId).getExploreAreaVec());
    }

    /** The items for the reached shares among the given ones, or an empty list. */
    public List<GameItem> takeExploreRewards(int tribeId, Collection<Integer> exploreIds) {
        if (!hasReputation(tribeId)) return List.of();
        var data = data(tribeId);
        int percent = explored(tribeId);
        var open =
                exploreIds.stream()
                        .distinct()
                        .map(id -> GameData.getTribalReputationExploreDataMap().get((int) id))
                        .filter(e -> e != null && e.getTribeId() == tribeId)
                        .filter(e -> !data.getTakenExplores().contains(e.getExploreId()))
                        .filter(e -> e.getExploreProgress() <= percent)
                        .toList();
        var items =
                CityReputationManager.give(
                        player,
                        open.stream().map(TribalReputationExploreData::getRewardId).toList(),
                        ActionReason.CityReputationExplore);
        if (!items.isEmpty()) {
            open.forEach(e -> data.getTakenExplores().add(e.getExploreId()));
            player.save();
        }
        return items;
    }

    // ---- rewards for several tribes at their last level ----

    private Set<Integer> takenTotals() {
        return donations().getTakenTotals();
    }

    public boolean takeTotalReward(int cityId, int configId) {
        var row = GameData.getReputationCityTotalRewardDataMap().get(configId);
        if (row == null
                || row.getCityId() != cityId
                || takenTotals().contains(configId)
                || finishedTribes(cityId) < row.getFinishedTribes()
                || CityReputationManager.give(
                                player, List.of(row.getRewardId()), ActionReason.CityReputationLevel)
                        .isEmpty()) return false;
        takenTotals().add(configId);
        player.save();
        return true;
    }

    // ---- deliveries ----

    /** This week's deliveries; the weekly limit counts them together with the requests of the cities. */
    private TribalDonationData donations() {
        if (player.getTribalDonations() == null) player.setTribalDonations(new TribalDonationData());
        var donations = player.getTribalDonations();
        long week = GameDay.weeklyResetTime(Utils.getCurrentSeconds());
        if (donations.getWeek() != week || donations.getDeliveries().isEmpty()) {
            donations.setWeek(week);
            donations.setDeliveries(draw(new Random()));
            player.save();
        }
        return donations;
    }

    static int donationsThisWeek(Player player) {
        return new TribalReputationManager(player).donations().finished();
    }

    /** Whether the tribe offers bounties and deliveries to this player. */
    boolean isOpen(int tribeId) {
        return hasReputation(tribeId) && data(tribeId).getLevel() >= OPEN_LEVEL;
    }

    /** The goods of a week, all still open. Each can go to any tribe. */
    static Map<Integer, Integer> draw(Random random) {
        var ids = new ArrayList<>(new TreeSet<>(GameData.getReputationDonationDataMap().keySet()));
        Collections.shuffle(ids, random);
        var deliveries = new TreeMap<Integer, Integer>();
        ids.stream()
                .limit(CityReputationManager.WEEKLY_REQUESTS)
                .forEach(id -> deliveries.put(id, 0));
        return deliveries;
    }

    public void sendDonations(int cityId) {
        var donations = donations();
        var rsp =
                GetCityReputationDonationInfoRsp.newBuilder()
                        .setCityId(cityId)
                        .setTotalDonationNum(donations.finished())
                        .setTotalAcceptRequestNum(
                                new CityReputationManager(player).acceptedThisWeek())
                        .setNextRefreshTime(
                                (int) GameDay.nextWeeklyResetTime(Utils.getCurrentSeconds()));
        donations
                .getDeliveries()
                .forEach(
                        (id, tribeId) -> {
                            if (GameData.getReputationDonationDataMap().get((int) id).getCityId() == cityId)
                                rsp.addDonationList(
                                        CityReputationDonationInfo.newBuilder()
                                                .setTribeId(tribeId)
                                                .setDonationId(id)
                                                .setIsFinished(tribeId != 0));
                        });
        send(PacketOpcodes.GetCityReputationDonationInfoRsp, rsp.build());
    }

    public boolean donate(int tribeId, int donationId) {
        var donations = donations();
        var row = GameData.getReputationDonationDataMap().get(donationId);
        if (row == null
                || donations.getDeliveries().getOrDefault(donationId, -1) != 0
                || !isOpen(tribeId)
                || data(tribeId).getLevel() >= maxLevel(tribeId)
                || new CityReputationManager(player).acceptedThisWeek() + donations.finished()
                        >= CityReputationManager.WEEKLY_REQUESTS
                || !player.getInventory().payItems(row.getCostItemList())) return false;
        donations.getDeliveries().put(donationId, tribeId);
        CityReputationManager.give(
                player,
                List.of(
                        GameData.getTribalReputationDataMap().get(tribeId).getDonationRewardId()),
                ActionReason.CityReputationDonation);
        player.save();
        return true;
    }

    /** The items for the finished quest lines among the given ones, or an empty list. */
    public List<GameItem> takeQuestRewards(int tribeId, Collection<Integer> parentQuests) {
        if (!hasReputation(tribeId)) return List.of();
        var data = data(tribeId);
        var open =
                parentQuests.stream()
                        .distinct()
                        .map(id -> GameData.getTribalReputationQuestDataMap().get((int) id))
                        .filter(q -> q != null && q.getTribeId() == tribeId)
                        .filter(q -> !data.getTakenQuests().contains(q.getParentQuestId()))
                        .filter(q -> isFinished(q.getParentQuestId()))
                        .toList();
        var items =
                CityReputationManager.give(
                        player,
                        open.stream().map(TribalReputationQuestData::getRewardId).toList(),
                        ActionReason.CityReputationQuest);
        if (!items.isEmpty()) {
            open.forEach(q -> data.getTakenQuests().add(q.getParentQuestId()));
            player.save();
        }
        return items;
    }

    private void send(int opcode, com.google.protobuf.GeneratedMessage message) {
        var packet = new BasePacket(opcode);
        packet.setData(message.toByteArray());
        player.sendPacket(packet);
    }
}
