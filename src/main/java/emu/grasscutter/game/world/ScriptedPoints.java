package emu.grasscutter.game.world;

import emu.grasscutter.game.entity.*;
import emu.grasscutter.game.entity.gadget.GadgetChest;
import emu.grasscutter.game.entity.gadget.chest.ChestTypeResolver;
import java.util.*;

/**
 * The chests and oculi of the scene scripts, next to which the imported map points would put a
 * second one. More than half the points of Fontaine, Natlan and Nod-Krai mark one the scripts have.
 */
final class ScriptedPoints {
    /** The points come from a map; they are a few metres off. */
    static final double SAME_PLACE_RANGE = 5;

    /** The groups of the imported points, see the SYNTH_GROUP_BASE of their helpers. */
    private static final int FIRST_POINT_GROUP = 910700000;

    private static final int LAST_POINT_GROUP = 910899999;

    private ScriptedPoints() {}

    /** The script chests and oculi of the scene that are still there to be taken. */
    static List<EntityGadget> in(Scene scene) {
        var found = new ArrayList<EntityGadget>();
        for (var entity : scene.getEntities().values()) {
            if (entity instanceof EntityGadget gadget && isScripted(gadget) && gadget.isAlive()) {
                found.add(gadget);
            }
        }
        return found;
    }

    static boolean isScripted(EntityGadget gadget) {
        int group = gadget.getGroupId();
        return group > 0 && (group < FIRST_POINT_GROUP || group > LAST_POINT_GROUP);
    }

    static boolean hasOneAt(List<EntityGadget> scripted, NodKraiExploreSpawnHelper.ExplorePoint point) {
        return scripted.stream()
                .anyMatch(gadget ->
                        isSamePlace(gadget.getPosition(), point.pos) && isSameKind(gadget, point));
    }

    /** Any chest stands for a chest point; an oculus or a shrine must be the very same object. */
    static boolean isSameKind(EntityGadget gadget, NodKraiExploreSpawnHelper.ExplorePoint point) {
        if (point.kind == null || !point.kind.startsWith("chest")) {
            return gadget.getGadgetId() == point.gadgetId;
        }
        var meta = gadget.getMetaGadget();
        return gadget.getContent() instanceof GadgetChest
                && (meta == null || meta.boss_chest == null)
                && ChestTypeResolver.isChest(gadget);
    }

    static boolean isSamePlace(Position scripted, Position point) {
        return scripted.computeDistance(point) <= SAME_PLACE_RANGE;
    }
}
