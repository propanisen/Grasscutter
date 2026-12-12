package emu.grasscutter.game.world;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.database.DatabaseHelper;
import emu.grasscutter.game.player.Player;
import emu.grasscutter.utils.FileUtils;
import emu.grasscutter.utils.JsonUtils;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Forces (wind currents and the like) that a script unlocked before the server saved forces.
 *
 * <p>A script calls {@code UnlockForce} once, when its puzzle is solved. The server only kept the
 * force in the scene's memory, so it was gone after the next login, and the solved puzzle never
 * unlocks it again. For the open-world scripts whose unlock follows from a saved group variable,
 * {@code scene/force_unlock_by_variable.json} names the variable and value; when a player's group
 * has that value, the force is saved for them.
 */
public final class ForceUnlockRepair {
    static final String RESOURCE = "/scene/force_unlock_by_variable.json";

    static final class Entry {
        int sceneId;
        int groupId;
        String variable;
        int value;
        int force;
    }

    private static List<Entry> entries;

    private ForceUnlockRepair() {}

    static synchronized List<Entry> entries() {
        if (entries == null) {
            try {
                var raw = new String(FileUtils.readResource(RESOURCE), StandardCharsets.UTF_8);
                entries = JsonUtils.loadToList(new StringReader(raw), Entry.class);
            } catch (Exception e) {
                Grasscutter.getLogger().error("Could not read " + RESOURCE, e);
                entries = List.of();
            }
        }
        return entries;
    }

    /** True when the group's saved variable shows that the script has unlocked the force. */
    static boolean unlockedBy(Entry entry, SceneGroupInstance group) {
        if (group == null || group.getCachedVariables() == null) return false;
        Integer value = group.getCachedVariables().get(entry.variable);
        return value != null && value == entry.value;
    }

    /** Saves the forces for the owner of this open-world scene whose puzzle is already solved. */
    static void apply(Scene scene, Player owner) {
        for (var entry : entries()) {
            if (entry.sceneId != scene.getId()) continue;
            var forces = owner.getUnlockedForces(entry.sceneId);
            if (forces.contains(entry.force)) continue;
            try {
                // A loaded group knows its latest value; otherwise read the saved one (read only,
                // so nothing is loaded into the scene for this).
                var manager = scene.getScriptManager();
                var group = manager == null ? null : manager.getGroupInstanceById(entry.groupId);
                if (group == null)
                    group = DatabaseHelper.loadGroupInstance(entry.groupId, owner);
                if (unlockedBy(entry, group)) {
                    forces.add(entry.force);
                    Grasscutter.getLogger()
                            .info(
                                    "Force {} in scene {} restored for uid {} (group {} is solved)",
                                    entry.force,
                                    entry.sceneId,
                                    owner.getUid(),
                                    entry.groupId);
                }
            } catch (RuntimeException e) {
                Grasscutter.getLogger().debug("Force repair failed for group {}", entry.groupId, e);
            }
        }
    }
}
