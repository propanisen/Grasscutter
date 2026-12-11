package emu.grasscutter.scripts;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.dungeons.fallback.MissingDomainFallbackManager;
import emu.grasscutter.utils.FileUtils;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Which scenes and groups have server scripts in {@code Scripts/Scene}.
 *
 * <p>A scene without block scripts loads, but stays empty: no people, monsters, gadgets or
 * triggers. A group without its script is never spawned. The community resource packs were built
 * from server scripts of an older game version, and the scripts never ship with the client, so
 * newer domains and newer quest scenes are missing. Domains, quests and world quests ask here
 * before they send a player into something that cannot work.
 */
public final class SceneScriptIndex {
    private static final Pattern BLOCK = Pattern.compile("scene(\\d+)_block\\d+\\.lua");
    private static final Pattern GROUP = Pattern.compile("scene\\d+_group(\\d+)\\.lua");

    private final IntSet scenesWithBlocks;
    private final IntSet groups;

    private static volatile SceneScriptIndex current;

    SceneScriptIndex(IntSet scenesWithBlocks, IntSet groups) {
        this.scenesWithBlocks = scenesWithBlocks;
        this.groups = groups;
    }

    /** The index of the loaded scripts, built on first use. */
    public static SceneScriptIndex get() {
        var index = current;
        if (index == null) {
            synchronized (SceneScriptIndex.class) {
                index = current;
                if (index == null) {
                    index = scan(FileUtils.getScriptPath("Scene"));
                    current = index;
                }
            }
        }
        return index;
    }

    /** Replaces the index, for tests. */
    static void use(SceneScriptIndex index) {
        current = index;
    }

    /** Lists the script files of every scene folder. */
    static SceneScriptIndex scan(Path sceneRoot) {
        var scenes = new IntOpenHashSet();
        var groups = new IntOpenHashSet();
        if (Files.isDirectory(sceneRoot)) {
            try (Stream<Path> files = Files.walk(sceneRoot, 2)) {
                files.forEach(file -> add(file.getFileName().toString(), scenes, groups));
            } catch (IOException | RuntimeException e) {
                Grasscutter.getLogger().warn("Cannot list scene scripts: {}", e.toString());
            }
        }
        Grasscutter.getLogger()
                .debug(
                        "Scene scripts: {} scenes with blocks, {} groups",
                        scenes.size(),
                        groups.size());
        return new SceneScriptIndex(scenes, groups);
    }

    static void add(String name, IntSet scenes, IntSet groups) {
        var block = BLOCK.matcher(name);
        if (block.matches()) {
            scenes.add(Integer.parseInt(block.group(1)));
            return;
        }
        var group = GROUP.matcher(name);
        if (group.matches()) groups.add(Integer.parseInt(group.group(1)));
    }

    /** Whether the scene has any block script, i.e. can spawn anything at all. */
    public boolean hasBlocks(int sceneId) {
        return this.scenesWithBlocks.contains(sceneId);
    }

    /**
     * Whether the scene can be played: it has block scripts, or it is a domain with a built-in
     * stand-in ({@link MissingDomainFallbackManager}).
     */
    public boolean canPlayScene(int sceneId) {
        return hasBlocks(sceneId) || MissingDomainFallbackManager.hasFallback(sceneId);
    }

    /** Whether the group has a script in any scene. */
    public boolean hasGroup(int groupId) {
        return this.groups.contains(groupId);
    }
}
