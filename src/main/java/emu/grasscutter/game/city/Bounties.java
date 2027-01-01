package emu.grasscutter.game.city;

import com.google.protobuf.GeneratedMessage;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.*;
import emu.grasscutter.game.battlepass.BattlePassSystem;
import emu.grasscutter.game.city.BountyData.Offer;
import emu.grasscutter.game.entity.*;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.*;
import emu.grasscutter.game.world.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetCityHuntingOfferRspOuterClass.GetCityHuntingOfferRsp;
import emu.grasscutter.net.proto.HuntingFailNotifyOuterClass.HuntingFailNotify;
import emu.grasscutter.net.proto.HuntingOfferDataOuterClass.HuntingOfferData;
import emu.grasscutter.net.proto.HuntingOfferStateOuterClass.HuntingOfferState;
import emu.grasscutter.net.proto.HuntingOngoingNotifyOuterClass.HuntingOngoingNotify;
import emu.grasscutter.net.proto.HuntingPairOuterClass.HuntingPair;
import emu.grasscutter.net.proto.HuntingRevealClueNotifyOuterClass.HuntingRevealClueNotify;
import emu.grasscutter.net.proto.HuntingRevealFinalNotifyOuterClass.HuntingRevealFinalNotify;
import emu.grasscutter.net.proto.HuntingStartNotifyOuterClass.HuntingStartNotify;
import emu.grasscutter.net.proto.HuntingSuccessNotifyOuterClass.HuntingSuccessNotify;
import emu.grasscutter.scripts.*;
import emu.grasscutter.scripts.constants.EventType;
import emu.grasscutter.scripts.data.*;
import emu.grasscutter.utils.*;
import java.time.ZonedDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bounties of the reputation cities. Each city offers three a week; a player can finish three a week
 * in all cities together. In Mondstadt and Liyue three clues lead to the enemy, elsewhere its place
 * is known at once. The places are groups of the scene scripts that ask for their content.
 */
public final class Bounties {
    static final int WEEKLY_LIMIT = 3;
    private static final int OFFERS = 3;
    private static final List<String> DIFFICULTIES =
            List.of("", "HUNTING_DIFFICULTY_MEDIUM", "HUNTING_DIFFICULTY_HARD");
    private static final int SCENE = 3;
    private static final float LOAD_RANGE = 100;
    private static final int CLEAN_UP_SECONDS = 20;

    /** What a hunt has in the world right now; it is built anew after a login. */
    private static final class Hunt {
        final int refreshId;
        boolean announced;
        int loadedGroup;
        // The group can be reported as loaded more than once; it is filled the first time only.
        boolean filled, suitesGiven;
        int placeGroup;
        Position place;
        /** The enemies still to be defeated at the current place. */
        final Set<Integer> targets = ConcurrentHashMap.newKeySet();

        long failTime;

        Hunt(int refreshId) {
            this.refreshId = refreshId;
        }
    }

    private static final Map<Integer, Hunt> HUNTS = new ConcurrentHashMap<>();

    private final Player player;
    private final BountyData data;

    public Bounties(Player player) {
        this.player = player;
        if (player.getBounties() == null) player.setBounties(new BountyData());
        this.data = player.getBounties();
    }

    // ---- offers ----

    public void sendOffers(int cityId) {
        var rsp =
                GetCityHuntingOfferRsp.newBuilder()
                        .setCityId(cityId)
                        .setCurWeekFinishedCount(data.getFinishedThisWeek())
                        .setNextRefreshTime(
                                (int) CityReputationManager.nextWeek(ZonedDateTime.now(ServerClock.zone()))
                                        .toEpochSecond());
        for (var offer : offers(cityId))
            rsp.addOfferList(
                    HuntingOfferData.newBuilder()
                            .setHuntingPair(pair(offer))
                            .setCityId(cityId)
                            .setState(state(offer)));
        var ongoing = ongoing();
        if (ongoing != null) rsp.setOngoingHuntingPair(pair(ongoing));
        send(PacketOpcodes.GetCityHuntingOfferRsp, rsp.build());
    }

    private HuntingOfferState state(Offer offer) {
        if (offer.isFinished()) return HuntingOfferState.HuntingOfferState_SUCC;
        return offer.getRefreshId() == data.getOngoing()
                ? HuntingOfferState.HuntingOfferState_STARTED
                : HuntingOfferState.HuntingOfferState_UNSTARTED;
    }

    /** Whether a reward waits in this city. */
    public boolean hasReward(int cityId) {
        return data.getOffers().stream()
                .anyMatch(o -> o.getCity() == cityId && o.isFinished() && !o.isPaid());
    }

    public int finishedThisWeek() {
        startWeek();
        return data.getFinishedThisWeek();
    }

    private List<Offer> offers(int cityId) {
        startWeek();
        var offers = data.getOffers().stream().filter(o -> o.getCity() == cityId).toList();
        if (offers.isEmpty()) {
            offers = draw(cityId, new Random());
            data.getOffers().addAll(offers);
            player.save();
        } else if (offers.stream().anyMatch(Offer::isPaid)) {
            replacePaid(offers, new Random());
            player.save();
        }
        return offers;
    }

    /**
     * The page counts the stars by the place in the list, so the list always holds three bounties: one
     * that is paid makes room for another of its difficulty. The limit of the week stays.
     */
    static void replacePaid(List<Offer> offers, Random random) {
        for (var offer : offers) {
            if (!offer.isPaid()) continue;
            var old = GameData.getHuntingRefreshDataMap().get(offer.getRefreshId());
            var taken = new HashSet<Integer>();
            for (var other : offers) {
                var row = GameData.getHuntingRefreshDataMap().get(other.getRefreshId());
                if (row != null) taken.add(row.getRegionId());
            }
            var rows = new ArrayList<>(GameData.getHuntingRefreshDataMap().values());
            rows.removeIf(row -> old == null
                    || row.getCityId() != offer.getCity()
                    || !row.getDifficulty().equals(old.getDifficulty())
                    || taken.contains(row.getRegionId())
                    || monstersOf(row).isEmpty());
            // Without another region the same place gets a new enemy.
            var next = rows.isEmpty() ? old : rows.get(random.nextInt(rows.size()));
            var monsters = next == null ? List.<HuntingMonsterData>of() : monstersOf(next);
            if (monsters.isEmpty()) continue;
            offer.setRefreshId(next.getId());
            offer.setMonsterConfigId(monsters.get(random.nextInt(monsters.size())).getConfigId());
            offer.setFinished(false);
            offer.setPaid(false);
        }
    }

    /** New offers every week; a reward that was not collected and the hunt itself are gone too. */
    void startWeek() {
        long week =
                CityReputationManager.nextWeek(ZonedDateTime.now(ServerClock.zone()))
                        .minusWeeks(1)
                        .toEpochSecond();
        if (data.getWeek() == week) return;
        if (data.getOngoing() != 0) fail();
        new TribalBounties(player).endWeek();
        data.setWeek(week);
        data.setOffers(new ArrayList<>());
        data.setFinishedThisWeek(0);
        player.save();
    }

    /** One bounty of each difficulty, each in another region, as far as the scripts know them. */
    static List<Offer> draw(int cityId, Random random) {
        var rows = new ArrayList<>(GameData.getHuntingRefreshDataMap().values());
        rows.removeIf(row -> row.getCityId() != cityId);
        Collections.shuffle(rows, random);
        var result = new ArrayList<Offer>();
        var regions = new HashSet<Integer>();
        for (int round = 0; round < 2 && result.size() < OFFERS; round++) {
            for (var difficulty : DIFFICULTIES) {
                if (result.size() == OFFERS) break;
                for (var row : rows) {
                    // The second round fills up when a difficulty has no place.
                    if (round == 0 && !row.getDifficulty().equals(difficulty)) continue;
                    if (regions.contains(row.getRegionId())) continue;
                    var monsters = monstersOf(row);
                    if (monsters.isEmpty()) continue;
                    regions.add(row.getRegionId());
                    result.add(
                            new Offer(
                                    cityId,
                                    row.getId(),
                                    monsters.get(random.nextInt(monsters.size())).getConfigId(),
                                    false,
                                    false));
                    break;
                }
            }
        }
        return result;
    }

    static List<HuntingMonsterData> monstersOf(HuntingRefreshData row) {
        var region = GameData.getHuntingRegionDataMap().get(row.getRegionId());
        if (region == null) return List.of();
        return GameData.getHuntingMonsterDataMap().values().stream()
                .filter(m -> m.getCityList().contains(row.getCityId()))
                .filter(m -> m.getDifficulty().equals(row.getDifficulty()))
                .filter(m -> region.getCertainFinalMonsterId().isEmpty()
                        || region.getCertainFinalMonsterId().contains(m.getConfigId()))
                .filter(m -> !placesOf(region, m).isEmpty())
                .toList();
    }

    /** The places where this enemy can stand. */
    private static List<Integer> placesOf(HuntingRegionData region, HuntingMonsterData monster) {
        return region.getDestinationGroup().stream()
                .filter(id -> {
                    var info = GameData.getHuntingGroupInfoDataMap().get((int) id);
                    if (info != null)
                        return monster.getCreatePosType().isEmpty()
                                || monster.getCreatePosType().equals(info.getPosType());
                    // The groups of Fontaine hold one enemy of their own instead of a point.
                    return FixedPlaces.enemyOf(id) == monster.getMonsterId();
                })
                .toList();
    }

    // ---- accept, give up, reward ----

    public boolean take(int cityId, HuntingPair pair) {
        startWeek();
        if (data.getOngoing() != 0 || data.getFinishedThisWeek() >= WEEKLY_LIMIT) return false;
        var offer = find(pair);
        if (offer == null || offer.getCity() != cityId || offer.isFinished()) return false;
        var refresh = GameData.getHuntingRefreshDataMap().get(offer.getRefreshId());
        var monster = GameData.getHuntingMonsterDataMap().get(offer.getMonsterConfigId());
        if (refresh == null || monster == null) return false;
        var region = GameData.getHuntingRegionDataMap().get(refresh.getRegionId());
        var places = new ArrayList<>(placesOf(region, monster));
        if (places.isEmpty()) return false;
        Collections.shuffle(places);
        data.setFinalGroup(places.get(0));
        data.setClueGroups(clues(region, monster.getSearchPointNum(), new Random()));
        data.setFinishedClues(0);
        data.setOngoing(offer.getRefreshId());
        player.save();
        HUNTS.put(player.getUid(), new Hunt(offer.getRefreshId()));
        return true;
    }

    /** Clues to pick up and clues guarded by enemies; those hidden in plants are left out. */
    static List<Integer> clues(HuntingRegionData region, int count, Random random) {
        if (count <= 0) return new ArrayList<>();
        var ids = new ArrayList<Integer>();
        for (int id : region.getClueGroup()) {
            var info = GameData.getHuntingGroupInfoDataMap().get(id);
            if (info != null && !"HUNTING_CLUE_GATHER".equals(info.getPointType())) ids.add(id);
        }
        Collections.shuffle(ids, random);
        return new ArrayList<>(ids.subList(0, Math.min(count, ids.size())));
    }

    public boolean giveUp() {
        if (ongoing() == null) return false;
        stop();
        return true;
    }

    public boolean takeReward(HuntingPair pair) {
        var offer = find(pair);
        if (offer == null || !offer.isFinished() || offer.isPaid()) return false;
        var refresh = GameData.getHuntingRefreshDataMap().get(offer.getRefreshId());
        if (refresh == null
                || CityReputationManager.give(
                                player,
                                List.of(refresh.getFinishRewardId()),
                                ActionReason.CityReputationRequest)
                        .isEmpty()) return false;
        offer.setPaid(true);
        player.save();
        return true;
    }

    private Offer find(HuntingPair pair) {
        return data.getOffers().stream()
                .filter(o -> o.getRefreshId() == pair.getRefreshId()
                        && o.getMonsterConfigId() == pair.getMonsterConfigId())
                .findFirst()
                .orElse(null);
    }

    private Offer ongoing() {
        return data.getOngoing() == 0
                ? null
                : data.getOffers().stream()
                        .filter(o -> o.getRefreshId() == data.getOngoing())
                        .findFirst()
                        .orElse(null);
    }

    private static HuntingPair pair(Offer offer) {
        return HuntingPair.newBuilder()
                .setRefreshId(offer.getRefreshId())
                .setMonsterConfigId(offer.getMonsterConfigId())
                .build();
    }

    // ---- the hunt ----

    private boolean isFinal() {
        return data.getFinishedClues() >= data.getClueGroups().size();
    }

    private int currentGroup() {
        return isFinal() ? data.getFinalGroup() : data.getClueGroups().get(data.getFinishedClues());
    }

    public static void onTick(Player player) {
        var data = player.getBounties();
        if (data == null || data.getOngoing() == 0) return;
        var scene = player.getScene();
        if (scene == null
                || scene.getId() != SCENE
                || scene.getWorld().getHost() != player
                || !scene.getScriptManager().isInit()) return;
        new Bounties(player).tick(scene);
    }

    private void tick(Scene scene) {
        var offer = ongoing();
        if (offer == null) {
            data.setOngoing(0);
            return;
        }
        var hunt =
                HUNTS.compute(
                        player.getUid(),
                        (uid, old) ->
                                old != null && old.refreshId == offer.getRefreshId()
                                        ? old
                                        : new Hunt(offer.getRefreshId()));
        int group = currentGroup();
        if (hunt.placeGroup != group) {
            hunt.place = placeOf(scene, group);
            hunt.placeGroup = group;
        }
        var place = hunt.place;
        if (place == null) {
            Grasscutter.getLogger().warn("Bounty place {} has no script", group);
            stop();
            return;
        }
        if (!hunt.announced) {
            hunt.announced = true;
            announce(offer, hunt, place);
        }
        double distance = player.getPosition().computeDistance(place);
        if (hunt.failTime == 0) {
            if (isInside(offer, player.getPosition())) start(offer, hunt, place);
        } else if (Utils.getCurrentSeconds() >= hunt.failTime) {
            fail();
            return;
        }
        if (hunt.loadedGroup != group && distance < LOAD_RANGE) load(scene, hunt, group);
    }

    /** Whether somebody stands in the circle the map shows for this bounty. */
    private static boolean isInside(Offer offer, Position position) {
        var refresh = GameData.getHuntingRefreshDataMap().get(offer.getRefreshId());
        var region =
                refresh == null
                        ? null
                        : GameData.getHuntingRegionDataMap().get(refresh.getRegionId());
        return region != null && region.contains(position);
    }

    private static Position placeOf(Scene scene, int groupId) {
        var group = scene.getScriptManager().findGroupMetadata(groupId);
        return group == null ? null : group.pos;
    }

    private void announce(Offer offer, Hunt hunt, Position place) {
        send(
                PacketOpcodes.HuntingOngoingNotify,
                HuntingOngoingNotify.newBuilder()
                        .setHuntingPair(pair(offer))
                        .setNextPosition(place.toProto())
                        .setFinishClueCount(data.getFinishedClues())
                        .setIsStarted(hunt.failTime != 0)
                        .setFailTime((int) hunt.failTime)
                        .setIsFinal(isFinal())
                        .build());
    }

    private void load(Scene scene, Hunt hunt, int groupId) {
        hunt.loadedGroup = groupId;
        hunt.targets.clear();
        hunt.filled = false;
        hunt.suitesGiven = false;
        // The place starts over with every hunt, whatever fell there before.
        if (scene.getLoadedGroups().stream().anyMatch(g -> g.id == groupId))
            scene.unregisterDynamicGroup(groupId);
        var saved = scene.getScriptManager().getCachedGroupInstanceById(groupId);
        if (saved != null) saved.getDeadEntities().clear();
        scene.loadDynamicGroup(groupId);
        int enemy = FixedPlaces.enemyOf(groupId);
        if (enemy == 0) return;
        for (var entity : scene.getEntities().values())
            if (entity instanceof EntityMonster monster
                    && monster.getGroupId() == groupId
                    && monster.getMonsterData().getId() == enemy) hunt.targets.add(monster.getId());
    }

    /** ScriptLib.RefreshHuntingClueGroup: the group asks for the enemies at its points. */
    public static boolean fill(SceneScriptManager scripts, SceneGroup group) {
        var player = scripts.getScene().getWorld().getHost();
        var hunt = player == null ? null : HUNTS.get(player.getUid());
        if (hunt == null || hunt.loadedGroup != group.id) return false;
        synchronized (hunt) {
            if (hunt.filled) return true;
            hunt.filled = true;
        }
        var bounties = new Bounties(player);
        var offer = bounties.ongoing();
        if (offer == null) return false;
        var points = points(group);
        if (bounties.isFinal()) {
            var wanted = GameData.getHuntingMonsterDataMap().get(offer.getMonsterConfigId());
            if (points.isEmpty()) return false;
            spawn(scripts.getScene(), hunt, group, points.get(0), wanted.getMonsterId(), wanted.getAffix());
            return true;
        }
        var info = GameData.getHuntingGroupInfoDataMap().get(group.id);
        if (info == null || info.getRefIndex().isEmpty()) return true;
        int kind = info.getRefIndex().get(new Random().nextInt(info.getRefIndex().size()));
        var enemies =
                GameData.getHuntingClueMonsterDataMap().values().stream()
                        .filter(m -> m.getMonsterGroupId() == kind)
                        .toList();
        for (int i = 0; i < Math.min(enemies.size(), points.size()); i++)
            spawn(scripts.getScene(), hunt, group, points.get(i), enemies.get(i).getMonsterId(), List.of());
        return true;
    }

    /** ScriptLib.GetHuntingMonsterExtraSuiteIndexVec. */
    public static List<Integer> extraSuites(Player player) {
        var hunt = player == null ? null : HUNTS.get(player.getUid());
        if (hunt == null) return List.of();
        synchronized (hunt) {
            if (hunt.suitesGiven) return List.of();
            hunt.suitesGiven = true;
        }
        var offer = new Bounties(player).ongoing();
        var monster =
                offer == null
                        ? null
                        : GameData.getHuntingMonsterDataMap().get(offer.getMonsterConfigId());
        return monster == null ? List.of() : monster.getSuiteId();
    }

    private static List<SceneGadget> points(SceneGroup group) {
        var table = group.getBindings() == null ? null : group.getBindings().get("points");
        return table == null
                ? List.of()
                : ScriptLoader.getSerializer().toList(SceneGadget.class, table);
    }

    private static void spawn(
            Scene scene,
            Hunt hunt,
            SceneGroup group,
            SceneGadget point,
            int monsterId,
            List<Integer> affixes) {
        var kind = GameData.getMonsterDataMap().get(monsterId);
        if (kind == null) return;
        var enemy =
                new EntityMonster(
                        scene, kind, point.pos, point.rot, scene.getLevelForMonster(0, 1), affixes);
        enemy.setGroupId(group.id);
        enemy.setBlockId(group.block_id);
        enemy.setConfigId(point.config_id);
        hunt.targets.add(enemy.getId());
        scene.addEntity(enemy);
    }

    /** The time runs from the moment the player enters the circle, clues included. */
    private void start(Offer offer, Hunt hunt, Position place) {
        var monster = GameData.getHuntingMonsterDataMap().get(offer.getMonsterConfigId());
        hunt.failTime = Utils.getCurrentSeconds() + monster.getLimitTime();
        send(
                PacketOpcodes.HuntingStartNotify,
                HuntingStartNotify.newBuilder()
                        .setHuntingPair(pair(offer))
                        .setCluePosition(place.toProto())
                        .setFailTime((int) hunt.failTime)
                        .setIsFinal(isFinal())
                        .build());
        // The clock of the client stood still until the first clue without this one.
        announce(offer, hunt, place);
    }

    public static void onMonsterDeath(EntityMonster monster) {
        if (HUNTS.isEmpty()) return;
        var player = monster.getScene().getWorld().getHost();
        var hunt = player == null ? null : HUNTS.get(player.getUid());
        if (hunt == null || !hunt.targets.remove(monster.getId()) || !hunt.targets.isEmpty()) return;
        var bounties = new Bounties(player);
        if (bounties.isFinal()) bounties.succeed(monster.getScene(), hunt);
        else bounties.finishClue(monster.getScene(), hunt);
    }

    /** A clue that lies on the ground. Returns whether the object was one. */
    public static boolean onGadget(Player player, EntityGadget gadget) {
        var hunt = HUNTS.get(player.getUid());
        if (hunt == null
                || player.getBounties() == null
                || gadget.getGroupId() != hunt.loadedGroup
                || !hunt.targets.isEmpty()) return false;
        var bounties = new Bounties(player);
        if (bounties.ongoing() == null || bounties.isFinal()) return false;
        bounties.finishClue(gadget.getScene(), hunt);
        return true;
    }

    private void finishClue(Scene scene, Hunt hunt) {
        int finished = currentGroup();
        var offer = ongoing();
        if (offer == null) return;
        data.setFinishedClues(data.getFinishedClues() + 1);
        player.save();
        hunt.loadedGroup = 0;
        cleanUp(scene, finished, 1);
        var place = placeOf(scene, currentGroup());
        if (place == null) return;
        if (isFinal())
            send(
                    PacketOpcodes.HuntingRevealFinalNotify,
                    HuntingRevealFinalNotify.newBuilder()
                            .setHuntingPair(pair(offer))
                            .setFinalPosition(place.toProto())
                            .setFinishedGroupId(finished)
                            .build());
        else
            send(
                    PacketOpcodes.HuntingRevealClueNotify,
                    HuntingRevealClueNotify.newBuilder()
                            .setHuntingPair(pair(offer))
                            .setCluePosition(place.toProto())
                            .setFinishedGroupId(finished)
                            .setFinishClueCount(data.getFinishedClues())
                            .build());
    }

    private void succeed(Scene scene, Hunt hunt) {
        var offer = ongoing();
        if (offer == null) return;
        offer.setFinished(true);
        data.setFinishedThisWeek(data.getFinishedThisWeek() + 1);
        data.setOngoing(0);
        HUNTS.remove(player.getUid());
        player.save();
        send(
                PacketOpcodes.HuntingSuccessNotify,
                HuntingSuccessNotify.newBuilder().setHuntingPair(pair(offer)).build());
        scene.getScriptManager()
                .callEvent(new ScriptArgs(hunt.loadedGroup, EventType.EVENT_HUNTING_FINISH_FINAL));
        cleanUp(scene, hunt.loadedGroup, CLEAN_UP_SECONDS);
        BattlePassSystem.count(player, WatcherTriggerType.TRIGGER_HUNTING_FINISH_NUM, 0, 1);
    }

    /** The time is up. The bounty can be accepted again. */
    private void fail() {
        var offer = ongoing();
        stop();
        if (offer != null)
            send(
                    PacketOpcodes.HuntingFailNotify,
                    HuntingFailNotify.newBuilder().setHuntingPair(pair(offer)).build());
    }

    private void stop() {
        var hunt = HUNTS.remove(player.getUid());
        data.setOngoing(0);
        player.save();
        var scene = player.getScene();
        if (hunt != null && hunt.loadedGroup != 0 && scene != null && scene.getId() == SCENE)
            cleanUp(scene, hunt.loadedGroup, 1);
    }

    private static void cleanUp(Scene scene, int groupId, int seconds) {
        if (groupId == 0) return;
        scene.getScheduler()
                .scheduleDelayedTask(() -> scene.unregisterDynamicGroup(groupId), seconds);
    }

    /** A hunt belongs to the world it was started in. */
    public static void onLogout(Player player) {
        HUNTS.remove(player.getUid());
    }

    private void send(int opcode, GeneratedMessage message) {
        var packet = new BasePacket(opcode);
        packet.setData(message.toByteArray());
        player.sendPacket(packet);
    }

    /** The places of Fontaine, whose groups name their enemy themselves. */
    static final class FixedPlaces {
        private static final Map<Integer, Integer> ENEMIES =
                Map.of(
                        133401447, 23050101,
                        133401168, 20051101,
                        133403369, 24066001,
                        133403370, 24061201,
                        133405016, 22110101,
                        133403378, 24010301);

        private FixedPlaces() {}

        static int enemyOf(int groupId) {
            return ENEMIES.getOrDefault(groupId, 0);
        }
    }
}
