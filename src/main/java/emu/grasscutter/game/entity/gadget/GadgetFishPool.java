package emu.grasscutter.game.entity.gadget;

import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.fishing.FishData;
import emu.grasscutter.data.excels.fishing.FishPoolData;
import emu.grasscutter.game.entity.EntityFish;
import emu.grasscutter.game.entity.EntityGadget;
import emu.grasscutter.game.fishing.FishPoolRecord;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.net.proto.FishPoolInfoOuterClass.FishPoolInfo;
import emu.grasscutter.net.proto.GadgetInteractReqOuterClass.GadgetInteractReq;
import emu.grasscutter.net.proto.SceneGadgetInfoOuterClass.SceneGadgetInfo;
import emu.grasscutter.net.proto.VisionTypeOuterClass.VisionType;
import emu.grasscutter.utils.GameDay;
import emu.grasscutter.utils.Utils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import javax.annotation.Nullable;

/** A fishing spot. It keeps its fish in the water and swaps them at 6:00 and 18:00. */
public final class GadgetFishPool extends GadgetContent {
    /** The two spots of the quest that teaches fishing; they never run empty. */
    private static final Set<Integer> QUEST_POOLS = Set.of(101, 102);

    /** Fish appear around the middle of the ripples, a little below the surface. */
    private static final float SPAWN_RADIUS = 2.5f;

    private static final float SPAWN_DEPTH = 0.5f;

    private final int poolId;
    private final List<Integer> areas;
    private final List<EntityFish> fish = new ArrayList<>();
    private Boolean night;

    public GadgetFishPool(EntityGadget gadget) {
        super(gadget);
        var meta = gadget.getMetaGadget();
        this.poolId = meta == null ? 0 : meta.fishing_id;
        this.areas =
                meta == null || meta.fishing_areas == null
                        ? List.of()
                        : List.copyOf(meta.fishing_areas);
    }

    public int getPoolId() {
        return this.poolId;
    }

    @Nullable public FishPoolData getData() {
        return GameData.getFishPoolDataMap().get(this.poolId);
    }

    public synchronized List<EntityFish> getFish() {
        return List.copyOf(this.fish);
    }

    @Override
    public boolean onInteract(Player player, GadgetInteractReq req) {
        return false;
    }

    @Override
    public void onBuildProto(SceneGadgetInfo.Builder gadgetInfo) {
        gadgetInfo.setFishPoolInfo(
                FishPoolInfo.newBuilder()
                        .setPoolId(this.poolId)
                        .addAllFishAreaList(this.areas)
                        .setTodayFishNum(this.caughtToday()));
    }

    /** The catches count for the owner of the world, whose spot it is. */
    @Nullable private FishPoolRecord record() {
        var host = getGadget().getScene().getWorld().getHost();
        return host == null ? null : host.getFishPools().get(this.poolId);
    }

    public int caughtToday() {
        var record = this.record();
        int now = Utils.getCurrentSeconds();
        return record == null ? 0 : record.since((int) GameDay.startOfDay(now));
    }

    private int capacity(FishPoolData data) {
        var record = this.record();
        if (record == null || QUEST_POOLS.contains(this.poolId)) return data.getMaxNum();
        return Math.max(0, data.getMaxNum() - record.missing(Utils.getCurrentSeconds()));
    }

    /** Called about once a second while the spot is loaded. */
    public synchronized void onTick() {
        var data = this.getData();
        var scene = getGadget().getScene();
        if (data == null || scene.getPlayers().isEmpty()) return;

        this.fish.removeIf(f -> scene.getEntityById(f.getId()) != f);

        boolean isNight = isNight(scene.getWorld().getGameTimeHours());
        boolean inUse =
                scene.getPlayers().stream()
                        .anyMatch(p -> p.getFishingManager().getPool() == getGadget());
        if (this.night == null || this.night != isNight) {
            // An empty spot gets its first fish even if somebody was faster than the scene.
            if (inUse && this.night != null) return;
            this.night = isNight;
            this.clear();
        }

        int wanted = this.capacity(data) - this.fish.size();
        if (wanted <= 0) return;
        var spawned = new ArrayList<EntityFish>();
        for (int i = 0; i < wanted; i++) {
            boolean ornamental = this.fish.stream().anyMatch(f -> f.getFishData().isOrnamental());
            var next = this.create(pick(data, isNight, !ornamental && isOrnamentalDay(data)));
            if (next == null) break;
            this.fish.add(next);
            spawned.add(next);
        }
        scene.addEntities(spawned, VisionType.VisionType_VISION_FISH_REFRESH);
    }

    private void clear() {
        getGadget()
                .getScene()
                .removeEntities(new ArrayList<>(this.fish), VisionType.VisionType_VISION_REMOVE);
        this.fish.clear();
    }

    /** The spot is gone, for example because its group was unloaded. */
    public synchronized void onRemoved() {
        this.clear();
    }

    @Nullable private EntityFish create(@Nullable FishData data) {
        var monster = data == null ? null : GameData.getMonsterDataMap().get(data.getMonsterId());
        if (monster == null) return null;
        double angle = ThreadLocalRandom.current().nextDouble(Math.PI * 2);
        double distance = Math.sqrt(ThreadLocalRandom.current().nextDouble()) * SPAWN_RADIUS;
        var center = getGadget().getPosition();
        var position =
                new Position(
                        center.getX() + (float) (Math.cos(angle) * distance),
                        center.getY() - SPAWN_DEPTH,
                        center.getZ() + (float) (Math.sin(angle) * distance));
        return new EntityFish(getGadget().getScene(), getGadget(), data, monster, position);
    }

    static boolean isNight(int hour) {
        return hour < 6 || hour >= 18;
    }

    /**
     * The table gives most spots a second stock with their ornamental fish and the number 3. It is
     * read as "one every three days"; the data does not say it in words.
     */
    private boolean isOrnamentalDay(FishPoolData data) {
        if (data.getStockGuarantee() == null || data.getStockGuarantee().isEmpty()) return false;
        int days = Math.max(1, data.getStockGuarantee().values().iterator().next());
        return (GameDay.date(Utils.getCurrentSeconds()).toEpochDay() + this.poolId) % days == 0;
    }

    @Nullable static FishData pick(FishPoolData pool, boolean night, boolean ornamental) {
        var weights = new HashMap<Integer, Integer>();
        var stocks =
                ornamental
                        ? pool.getStockGuarantee().keySet()
                        : pool.getStockList() == null ? List.<Integer>of() : pool.getStockList();
        for (int id : stocks) {
            var stock = GameData.getFishStockDataMap().get(id);
            if (stock == null || stock.getFishWeight() == null || !stock.isActive(night)) continue;
            stock.getFishWeight().forEach((fish, weight) -> weights.merge(fish, weight, Integer::sum));
        }
        return GameData.getFishDataMap().get(draw(weights));
    }

    /** Draws a key by weight, 0 if there is none. */
    static int draw(Map<Integer, Integer> weights) {
        int total = weights.values().stream().mapToInt(w -> Math.max(0, w)).sum();
        if (total <= 0) return 0;
        int roll = ThreadLocalRandom.current().nextInt(total);
        for (var entry : weights.entrySet()) {
            roll -= Math.max(0, entry.getValue());
            if (roll < 0) return entry.getKey();
        }
        return 0;
    }
}
