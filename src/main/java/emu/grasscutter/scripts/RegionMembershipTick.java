package emu.grasscutter.scripts;

import static emu.grasscutter.GameConstants.ENTITY_ID_BIT_SHIFT;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.entity.EntityRegion;
import emu.grasscutter.game.entity.GameEntity;
import emu.grasscutter.game.props.EntityIdType;
import emu.grasscutter.game.world.Position;
import emu.grasscutter.scripts.constants.EventType;
import emu.grasscutter.scripts.data.ScriptArgs;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.ArrayList;
import java.util.Map;

/** Region membership updates without stream pipelines or quadratic ID lookups. */
public final class RegionMembershipTick {
    private RegionMembershipTick() {}

    /** Longest path between two ticks that still counts as movement rather than a teleport. */
    static final float MAX_SWEEP_DISTANCE = 80f;

    /** Spacing of the points tested along a swept path. */
    static final float SWEEP_STEP = 1f;

    public static void check(SceneScriptManager manager, Map<Integer, EntityRegion> regions) {
        check(manager, regions, null);
    }

    /**
     * Whether an avatar moving from {@code from} to {@code to} since the last tick passed through
     * the region. A fast glide (wind currents, speed rings) can cross a small region between two
     * position updates, so only testing the end point misses it.
     */
    static boolean sweptContains(
            emu.grasscutter.scripts.data.SceneRegion region, Position from, Position to) {
        if (region.contains(to)) return true;
        if (from == null) return false;
        float dx = to.getX() - from.getX(),
                dy = to.getY() - from.getY(),
                dz = to.getZ() - from.getZ();
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length <= SWEEP_STEP || length > MAX_SWEEP_DISTANCE) return false;
        int steps = (int) Math.ceil(length / SWEEP_STEP);
        var point = new Position();
        for (int i = 1; i < steps; i++) {
            float t = (float) i / steps;
            point.set(from.getX() + dx * t, from.getY() + dy * t, from.getZ() + dz * t);
            if (region.contains(point)) return true;
        }
        return false;
    }

    private static boolean isAvatar(int entityId) {
        return EntityIdType.toEntityType(entityId >> ENTITY_ID_BIT_SHIFT)
                == emu.grasscutter.game.props.EntityType.Avatar;
    }

    /**
     * Updates region membership. With {@code lastPositions}, avatars that passed through a region
     * between two ticks count as entering it; they stay members until the next tick, which then
     * raises the leave event.
     */
    public static void check(
            SceneScriptManager manager,
            Map<Integer, EntityRegion> regions,
            Map<Integer, Position> lastPositions) {
        if (regions.isEmpty()) {
            if (lastPositions != null) rememberAvatarPositions(manager, lastPositions);
            return;
        }

        for (var region : regions.values()) {
            var entities = new ArrayList<GameEntity>();
            var passedThrough = new IntOpenHashSet();
            // An earlier region event can spawn or remove entities for this region.
            for (var entity : manager.getScene().getEntities().values()) {
                if (region.getMetaRegion().contains(entity.getPosition())) {
                    entities.add(entity);
                } else if (lastPositions != null
                        && isAvatar(entity.getId())
                        && !region.getEntities().contains(entity.getId())
                        && sweptContains(
                                region.getMetaRegion(),
                                lastPositions.get(entity.getId()),
                                entity.getPosition())) {
                    entities.add(entity);
                    passedThrough.add(entity.getId());
                }
            }

            var entityIds = new IntOpenHashSet(entities.size());
            var orderedIds = new int[entities.size()];
            for (int i = 0; i < entities.size(); i++) {
                var entityId = entities.get(i).getId();
                orderedIds[i] = entityId;
                entityIds.add(entityId);
            }

            var enterEntities = new ArrayList<Integer>();
            for (var entityId : orderedIds) {
                if (!region.getEntities().contains(entityId)) {
                    enterEntities.add(entityId);
                }
            }

            var leaveEntities = new ArrayList<Integer>();
            for (var entityId : region.getEntities()) {
                if (!entityIds.contains(entityId.intValue())) {
                    leaveEntities.add(entityId);
                }
            }

            for (var entity : entities) {
                region.addEntity(entity);
            }

            for (var targetId : enterEntities) {
                if (EntityIdType.toEntityType(targetId >> ENTITY_ID_BIT_SHIFT).getValue() == 19) {
                    continue;
                }
                Grasscutter.getLogger()
                        .trace("Call EVENT_ENTER_REGION_{}", region.getMetaRegion().config_id);
                manager.callEvent(
                        new ScriptArgs(
                                        region.getGroupId(),
                                        EventType.EVENT_ENTER_REGION,
                                        region.getConfigId())
                                .setEventSource(
                                        EntityIdType.toEntityType(targetId >> ENTITY_ID_BIT_SHIFT)
                                                .getValue())
                                .setSourceEntityId(region.getId())
                                .setTargetEntityId(targetId));
            }

            // Event callbacks can move or remove an entity; retain the live cleanup check.
            for (var entityId : region.getEntities()) {
                var entity = manager.getScene().getEntityById(entityId);
                if (entity == null
                        || !passedThrough.contains(entityId.intValue())
                                && !region.getMetaRegion().contains(entity.getPosition())) {
                    region.removeEntity(entityId);
                }
            }

            for (var targetId : leaveEntities) {
                if (EntityIdType.toEntityType(targetId >> ENTITY_ID_BIT_SHIFT).getValue() == 19) {
                    continue;
                }
                manager.callEvent(
                        new ScriptArgs(
                                        region.getGroupId(),
                                        EventType.EVENT_LEAVE_REGION,
                                        region.getConfigId())
                                .setEventSource(
                                        EntityIdType.toEntityType(targetId >> ENTITY_ID_BIT_SHIFT)
                                                .getValue())
                                .setSourceEntityId(region.getId())
                                .setTargetEntityId(targetId));
            }
        }
        if (lastPositions != null) rememberAvatarPositions(manager, lastPositions);
    }

    private static void rememberAvatarPositions(
            SceneScriptManager manager, Map<Integer, Position> lastPositions) {
        lastPositions.clear();
        for (var entity : manager.getScene().getEntities().values()) {
            if (isAvatar(entity.getId())) {
                lastPositions.put(entity.getId(), new Position(entity.getPosition()));
            }
        }
    }
}
