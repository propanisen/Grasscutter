package emu.grasscutter.game.city;

import com.google.protobuf.GeneratedMessage;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.*;
import emu.grasscutter.data.excels.monster.MonsterData;
import emu.grasscutter.game.battlepass.BattlePassSystem;
import emu.grasscutter.game.city.BountyData.TribalOffer;
import emu.grasscutter.game.entity.*;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.props.*;
import emu.grasscutter.game.world.*;
import emu.grasscutter.net.packet.*;
import emu.grasscutter.net.proto.GetHuntingV2OfferRspOuterClass.*;
import emu.grasscutter.net.proto.HuntingOfferStateOuterClass.HuntingOfferState;
import emu.grasscutter.net.proto.HuntingV2FailNotifyOuterClass.*;
import emu.grasscutter.net.proto.HuntingV2OfferUpdateNotifyOuterClass.*;
import emu.grasscutter.net.proto.HuntingV2OngoingNotifyOuterClass.HuntingV2OngoingNotify;
import emu.grasscutter.net.proto.HuntingV2StartNotifyOuterClass.HuntingV2StartNotify;
import emu.grasscutter.net.proto.HuntingV2SuccessNotifyOuterClass.HuntingV2SuccessNotify;
import emu.grasscutter.net.proto.VisionTypeOuterClass.VisionType;
import emu.grasscutter.scripts.data.*;
import emu.grasscutter.utils.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bounties of Natlan. The player accepts a place for a tribe of their choice, goes there and picks
 * the difficulty at the notice board; only then the enemies appear and the time runs. They share
 * the weekly limit with the {@link Bounties} of the cities.
 */
public final class TribalBounties {
    /** As many as the week allows: the page can accept all of them at once. */
    private static final int OFFERS = Bounties.WEEKLY_LIMIT;
    private static final int SCENE = 3;
    private static final int BOARD = 73003028;
    private static final int ENEMY_DISTANCE = 6;
    private static final int LOAD_DISTANCE = 150;
    private static final int CLEAN_UP_SECONDS = 15;
    private static final List<String> DIFFICULTIES =
            List.of("", "HUNTING_DIFFICULTY_MEDIUM", "HUNTING_DIFFICULTY_HARD");

    /** The fight that runs in the world of a player. */
    private record Hunt(
            int regionId, int difficulty, int configId, long failTime, int target, List<Integer> all) {}

    private static final Map<Integer, Hunt> HUNTS = new ConcurrentHashMap<>();

    private final Player player;
    private final BountyData data;

    public TribalBounties(Player player) {
        this.player = player;
        if (player.getBounties() == null) player.setBounties(new BountyData());
        this.data = player.getBounties();
    }

    /** The script of a bounty place lists its enemies, but they only come for a hunt. */
    public static boolean keepsEnemiesAway(int groupId) {
        return regionOf(groupId) != null;
    }

    /** The notice board of a place is only there while the bounty is accepted. */
    public static boolean keepsBoardAway(Scene scene, int groupId, SceneGadget gadget) {
        if (gadget.gadget_id != BOARD) return false;
        var region = regionOf(groupId);
        if (region == null) return false;
        var host = scene.getWorld().getHost();
        return host == null || !isAccepted(host.getBounties(), region.getId());
    }

    static boolean isAccepted(BountyData data, int regionId) {
        return data != null
                && data.getTribalOffers().stream()
                        .anyMatch(o ->
                                o.getRegion() == regionId && o.getTribe() != 0 && !o.isFinished());
    }

    /** Puts up or takes down the boards of the places that are loaded right now. */
    private void updateBoards() {
        var scene = player.getScene();
        if (scene == null || scene.getId() != SCENE || scene.getWorld().getHost() != player) return;
        for (var region : GameData.getHuntingV2RegionDataMap().values()) {
            int groupId = region.getGroupId();
            var group =
                    scene.getLoadedGroups().stream()
                            .filter(g -> g.id == groupId)
                            .findFirst()
                            .orElse(null);
            if (group == null || group.gadgets == null) continue;
            for (var gadget : group.gadgets.values()) {
                if (gadget.gadget_id != BOARD) continue;
                var there = scene.getEntityByConfigId(gadget.config_id, groupId);
                boolean wanted = isAccepted(data, region.getId());
                // The client leaves the board standing when it is told that it died.
                if (there != null && !wanted)
                    scene.removeEntity(there, VisionType.VisionType_VISION_REMOVE);
                if (there == null && wanted) {
                    var board =
                            scene.getScriptManager().createGadget(groupId, group.block_id, gadget);
                    if (board != null) scene.addEntity(board);
                }
            }
        }
    }

    private static HuntingV2RegionData regionOf(int groupId) {
        for (var region : GameData.getHuntingV2RegionDataMap().values())
            if (region.getGroupId() == groupId) return region;
        return null;
    }

    // ---- offers ----

    public void sendOffers(int cityId) {
        var rsp =
                GetHuntingV2OfferRsp.newBuilder()
                        .setCityId(cityId)
                        .setCurWeekFinishedCount(new Bounties(player).finishedThisWeek())
                        .setNextRefreshTime(
                                (int) GameDay.nextWeeklyResetTime(Utils.getCurrentSeconds()));
        for (var offer : offers(cityId))
            rsp.addOfferList(
                    HuntingV2OfferData.newBuilder()
                            .setRegionId(offer.getRegion())
                            .setBundleId(offer.getBundle())
                            .setTribeId(offer.getTribe())
                            .setState(state(offer)));
        send(PacketOpcodes.GetHuntingV2OfferRsp, rsp.build());
    }

    private static HuntingOfferState state(TribalOffer offer) {
        if (offer.isFinished()) return HuntingOfferState.HuntingOfferState_SUCC;
        return offer.getTribe() != 0
                ? HuntingOfferState.HuntingOfferState_STARTED
                : HuntingOfferState.HuntingOfferState_UNSTARTED;
    }

    private List<TribalOffer> offers(int cityId) {
        new Bounties(player).startWeek();
        if (data.getTribalOffers().isEmpty()) {
            data.setTribalOffers(new ArrayList<>(draw(cityId, new Random())));
            player.save();
        }
        return data.getTribalOffers();
    }

    /** Places for a week, each with an enemy that belongs there. */
    static List<TribalOffer> draw(int cityId, Random random) {
        var regions = new ArrayList<>(GameData.getHuntingV2RegionDataMap().values());
        regions.removeIf(r -> r.getCityId() != cityId || r.getBundleIds().isEmpty());
        Collections.shuffle(regions, random);
        return regions.stream()
                .limit(OFFERS)
                .map(r ->
                        new TribalOffer(
                                r.getId(),
                                r.getBundleIds().get(random.nextInt(r.getBundleIds().size())),
                                0,
                                false))
                .toList();
    }

    /** Tells the client which places are accepted. */
    public void sendAccepted() {
        var notify = HuntingV2OfferUpdateNotify.newBuilder();
        for (var offer : data.getTribalOffers())
            if (offer.getTribe() != 0 && !offer.isFinished())
                notify.addOfferList(
                        HuntingV2OfferBrief.newBuilder()
                                .setRegionId(offer.getRegion())
                                .setTribeId(offer.getTribe())
                                .setBundleId(offer.getBundle()));
        send(PacketOpcodes.HuntingV2OfferUpdateNotify, notify.build());
        updateBoards();
    }

    private TribalOffer find(int regionId) {
        return data.getTribalOffers().stream()
                .filter(o -> o.getRegion() == regionId)
                .findFirst()
                .orElse(null);
    }

    /** Accepts one place for a tribe, or with region 0 all that are left. */
    public boolean take(int regionId, int tribeId) {
        if (regionId != 0) return takeOne(regionId, tribeId);
        boolean any = false;
        for (var offer : List.copyOf(data.getTribalOffers()))
            any |= takeOne(offer.getRegion(), tribeId);
        return any;
    }

    private boolean takeOne(int regionId, int tribeId) {
        int finished = new Bounties(player).finishedThisWeek();
        var offer = find(regionId);
        long accepted =
                data.getTribalOffers().stream()
                        .filter(o -> o.getTribe() != 0 && !o.isFinished())
                        .count();
        if (offer == null
                || offer.isFinished()
                || offer.getTribe() != 0
                || !new TribalReputationManager(player).isOpen(tribeId)
                || finished + accepted >= Bounties.WEEKLY_LIMIT) return false;
        offer.setTribe(tribeId);
        player.save();
        return true;
    }

    public boolean giveUp(int regionId) {
        var offer = find(regionId);
        if (offer == null || offer.getTribe() == 0 || offer.isFinished()) return false;
        var hunt = HUNTS.get(player.getUid());
        if (hunt != null && hunt.regionId() == regionId)
            fail(hunt, HuntingV2FailReason.HuntingV2FailReason_GIVEUP);
        offer.setTribe(0);
        player.save();
        return true;
    }

    // ---- the hunt ----

    /** The enemy of a bundle at a difficulty: 0 easy, 1 medium, 2 hard. */
    static HuntingV2MonsterData enemy(int bundleId, int difficulty) {
        if (difficulty < 0 || difficulty >= DIFFICULTIES.size()) return null;
        return GameData.getHuntingV2MonsterDataMap().values().stream()
                .filter(m -> m.getBundleId() == bundleId)
                .filter(m -> m.getDifficulty().equals(DIFFICULTIES.get(difficulty)))
                .findFirst()
                .orElse(null);
    }

    public boolean start(int groupId, int difficulty) {
        var region = regionOf(groupId);
        var offer = region == null ? null : find(region.getId());
        var scene = player.getScene();
        if (offer == null
                || offer.getTribe() == 0
                || offer.isFinished()
                || HUNTS.containsKey(player.getUid())
                || scene == null
                || scene.getId() != SCENE
                || scene.getWorld().getHost() != player) return false;
        var config = enemy(offer.getBundle(), difficulty);
        var bundle = GameData.getHuntingV2MonsterBundleDataMap().get(offer.getBundle());
        var group = scene.getScriptManager().getGroupById(groupId);
        if (config == null || bundle == null || group == null) {
            Grasscutter.getLogger()
                    .warn("Bounty place {} cannot start at difficulty {}", groupId, difficulty);
            return false;
        }
        int target = 0;
        var all = new ArrayList<Integer>();
        for (var place : group.monsters == null ? List.<SceneMonster>of() : group.monsters.values()) {
            var kind = GameData.getMonsterDataMap().get(place.monster_id);
            if (kind == null) continue;
            boolean wanted = place.monster_id == bundle.getMonsterId();
            var affixes = new ArrayList<Integer>();
            if (wanted) {
                affixes.addAll(bundle.getAffix());
                affixes.addAll(config.getAffix());
            } else if (place.affix != null) affixes.addAll(place.affix);
            var enemy = spawn(scene, group, kind, place.pos, place.rot, affixes);
            enemy.setConfigId(place.config_id);
            scene.addEntity(enemy);
            all.add(enemy.getId());
            if (wanted) target = enemy.getId();
        }
        // The scripts of two places know no enemy, only the data of the bounty names it.
        if (target == 0) {
            var kind = GameData.getMonsterDataMap().get(bundle.getMonsterId());
            if (kind == null) return false;
            var affixes = new ArrayList<>(bundle.getAffix());
            affixes.addAll(config.getAffix());
            var enemy =
                    spawn(
                            scene,
                            group,
                            kind,
                            besideTheBoard(region, player.getPosition()),
                            new Position(player.getRotation()),
                            affixes);
            scene.addEntity(enemy);
            all.add(enemy.getId());
            target = enemy.getId();
        }
        var hunt =
                new Hunt(
                        region.getId(),
                        difficulty,
                        config.getId(),
                        Utils.getCurrentSeconds() + config.getLimitTime(),
                        target,
                        all);
        HUNTS.put(player.getUid(), hunt);
        return true;
    }

    private static EntityMonster spawn(
            Scene scene,
            SceneGroup group,
            MonsterData kind,
            Position pos,
            Position rot,
            List<Integer> affixes) {
        var enemy =
                new EntityMonster(scene, kind, pos, rot, scene.getLevelForMonster(0, 1), affixes);
        enemy.setGroupId(group.id);
        enemy.setBlockId(group.block_id);
        return enemy;
    }

    /** A few steps from the board on the side the player came from, where the ground is open. */
    static Position besideTheBoard(HuntingV2RegionData region, Position player) {
        double x = 1, z = 0;
        if (region.getCenterPosList().size() >= 3) {
            x = player.getX() - region.getCenterPosList().get(0);
            z = player.getZ() - region.getCenterPosList().get(2);
        }
        double length = Math.hypot(x, z);
        if (length < 0.1) {
            x = 1;
            z = 0;
            length = 1;
        }
        return new Position(
                (float) (player.getX() + x / length * ENEMY_DISTANCE),
                player.getY() + 0.5f,
                (float) (player.getZ() + z / length * ENEMY_DISTANCE));
    }

    /** The clock of the client; sent after the answer to the choice of the difficulty. */
    public void announce() {
        var hunt = HUNTS.get(player.getUid());
        if (hunt == null) return;
        send(
                PacketOpcodes.HuntingV2StartNotify,
                HuntingV2StartNotify.newBuilder()
                        .setRegionId(hunt.regionId())
                        .setMonsterConfigId(hunt.configId())
                        .setFailTime((int) hunt.failTime())
                        .build());
        send(
                PacketOpcodes.HuntingV2OngoingNotify,
                HuntingV2OngoingNotify.newBuilder()
                        .setRegionId(hunt.regionId())
                        .setMonsterConfigId(hunt.configId())
                        .setFailTime((int) hunt.failTime())
                        .build());
    }

    /** Some places only load on demand: their group waits until the bounty is accepted. */
    private static void loadPlaces(Player player) {
        var data = player.getBounties();
        var scene = player.getScene();
        if (data == null
                || data.getTribalOffers().isEmpty()
                || scene == null
                || scene.getId() != SCENE
                || scene.getWorld().getHost() != player) return;
        for (var offer : data.getTribalOffers()) {
            var region = GameData.getHuntingV2RegionDataMap().get(offer.getRegion());
            if (region == null
                    || !isAccepted(data, offer.getRegion())
                    || !isNear(region, player.getPosition())) continue;
            int groupId = region.getGroupId();
            if (scene.getLoadedGroups().stream().anyMatch(g -> g.id == groupId)) continue;
            var group = scene.getScriptManager().getGroupById(groupId);
            if (group != null && group.dynamic_load) scene.loadDynamicGroup(groupId);
        }
    }

    static boolean isNear(HuntingV2RegionData region, Position position) {
        if (region.getCenterPosList().size() < 3) return false;
        double x = position.getX() - region.getCenterPosList().get(0);
        double z = position.getZ() - region.getCenterPosList().get(2);
        return Math.hypot(x, z) <= LOAD_DISTANCE;
    }

    public static void onTick(Player player) {
        loadPlaces(player);
        var hunt = HUNTS.get(player.getUid());
        if (hunt == null) return;
        var bounties = new TribalBounties(player);
        var region = GameData.getHuntingV2RegionDataMap().get(hunt.regionId());
        if (player.getSceneId() != SCENE)
            bounties.fail(hunt, HuntingV2FailReason.HuntingV2FailReason_LEAVE_SCENE);
        else if (Utils.getCurrentSeconds() >= hunt.failTime())
            bounties.fail(hunt, HuntingV2FailReason.HuntingV2FailReason_TIMEOUT);
        else if (isOutside(region, player.getPosition()))
            bounties.fail(hunt, HuntingV2FailReason.HuntingV2FailReason_LEAVE_REGION);
        else if (player.getTeamManager().getActiveTeam().stream().noneMatch(EntityAvatar::isAlive))
            bounties.fail(hunt, HuntingV2FailReason.HuntingV2FailReason_AVATAR_DIE);
    }

    static boolean isOutside(HuntingV2RegionData region, Position position) {
        if (region == null || region.getCenterPosList().size() < 3) return false;
        double x = position.getX() - region.getCenterPosList().get(0);
        double z = position.getZ() - region.getCenterPosList().get(2);
        return region.getLeaveRadius() > 0 && Math.hypot(x, z) > region.getLeaveRadius();
    }

    public static void onMonsterDeath(EntityMonster monster) {
        if (HUNTS.isEmpty()) return;
        var player = monster.getScene().getWorld().getHost();
        var hunt = player == null ? null : HUNTS.get(player.getUid());
        if (hunt != null && hunt.target() == monster.getId())
            new TribalBounties(player).succeed(hunt);
    }

    private void succeed(Hunt hunt) {
        if (!HUNTS.remove(player.getUid(), hunt)) return;
        cleanUp(hunt, CLEAN_UP_SECONDS);
        var offer = find(hunt.regionId());
        if (offer == null) return;
        offer.setFinished(true);
        data.setFinishedThisWeek(data.getFinishedThisWeek() + 1);
        player.save();
        send(
                PacketOpcodes.HuntingV2SuccessNotify,
                HuntingV2SuccessNotify.newBuilder()
                        .setRegionId(hunt.regionId())
                        .setMonsterConfigId(hunt.configId())
                        .build());
        // There is no message to collect a reward later, so it comes with the victory.
        var tribe = GameData.getTribalReputationDataMap().get(offer.getTribe());
        if (tribe != null && hunt.difficulty() < tribe.getHuntingRewardIds().size())
            CityReputationManager.give(
                    player,
                    List.of(tribe.getHuntingRewardIds().get(hunt.difficulty())),
                    ActionReason.CityReputationRequest);
        sendAccepted();
        BattlePassSystem.count(player, WatcherTriggerType.TRIGGER_HUNTING_FINISH_NUM, 0, 1);
    }

    /** The place stays accepted and can be tried again. */
    private void fail(Hunt hunt, HuntingV2FailReason reason) {
        if (!HUNTS.remove(player.getUid(), hunt)) return;
        cleanUp(hunt, 0);
        send(
                PacketOpcodes.HuntingV2FailNotify,
                HuntingV2FailNotify.newBuilder()
                        .setRegionId(hunt.regionId())
                        .setMonsterConfigId(hunt.configId())
                        .setReason(reason)
                        .build());
    }

    /** The week is over: the hunt and the offers with it. */
    void endWeek() {
        var hunt = HUNTS.get(player.getUid());
        if (hunt != null) fail(hunt, HuntingV2FailReason.HuntingV2FailReason_CROSS_WEEK);
        data.setTribalOffers(new ArrayList<>());
        sendAccepted();
    }

    /** Right away when the hunt is lost: the scheduler waits while a player has a page open. */
    private void cleanUp(Hunt hunt, int seconds) {
        var scene = player.getScene();
        if (scene == null || scene.getId() != SCENE) return;
        Runnable remove = () -> removeEnemies(scene, hunt.all());
        if (seconds == 0) remove.run();
        else scene.getScheduler().scheduleDelayedTask(remove, seconds);
    }

    /** The client leaves an enemy standing when it is told that it died with health left. */
    static void removeEnemies(Scene scene, List<Integer> ids) {
        for (int id : ids) {
            var enemy = scene.getEntityById(id);
            if (enemy != null) scene.removeEntity(enemy, VisionType.VisionType_VISION_REMOVE);
        }
    }

    public static void onLogout(Player player) {
        var hunt = HUNTS.remove(player.getUid());
        if (hunt != null) new TribalBounties(player).cleanUp(hunt, 0);
    }

    private void send(int opcode, GeneratedMessage message) {
        var packet = new BasePacket(opcode);
        packet.setData(message.toByteArray());
        player.sendPacket(packet);
    }
}
