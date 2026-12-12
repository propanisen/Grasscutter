package emu.grasscutter.scripts;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.dungeons.fallback.MissingDomainFallbackManager;
import emu.grasscutter.utils.FileUtils;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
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
    private static final Pattern NUMERIC_LITERAL = Pattern.compile("\"(\\d{10,})\"");
    private static final Pattern STRING_LITERAL = Pattern.compile("\"([^\"\\r\\n]{1,64})\"");
    // Groups the resource pack only rebuilt from spawn data: entities, but no triggers or code.
    private static final String STUB_HEADER = "-- Auto-generated spawn data";
    // Signs that a script makes notify names at run time: string concatenation, shared code, or a
    // notify sent from a variable.
    private static final Pattern BUILT_NAMES =
            Pattern.compile("\\.\\.|\\brequire\\b|AddQuestProgress\\(\\s*context\\s*,\\s*[^\"\\s]");

    private final IntSet scenesWithBlocks;
    private final IntSet groups;
    private final Path scriptRoot;
    private final Int2ObjectMap<Path> groupFiles;
    private volatile Set<String> numericLiterals;
    private volatile Set<String> stringLiterals;

    private static volatile SceneScriptIndex current;

    SceneScriptIndex(IntSet scenesWithBlocks, IntSet groups) {
        this(scenesWithBlocks, groups, null, new Int2ObjectOpenHashMap<>());
    }

    SceneScriptIndex(
            IntSet scenesWithBlocks,
            IntSet groups,
            Path scriptRoot,
            Int2ObjectMap<Path> groupFiles) {
        this.scenesWithBlocks = scenesWithBlocks;
        this.groups = groups;
        this.scriptRoot = scriptRoot;
        this.groupFiles = groupFiles;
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
        var groupFiles = new Int2ObjectOpenHashMap<Path>();
        if (Files.isDirectory(sceneRoot)) {
            try (Stream<Path> files = Files.walk(sceneRoot, 2)) {
                files.forEach(file -> {
                    var name = file.getFileName().toString();
                    add(name, scenes, groups);
                    var group = GROUP.matcher(name);
                    if (group.matches()) groupFiles.put(Integer.parseInt(group.group(1)), file);
                });
            } catch (IOException | RuntimeException e) {
                Grasscutter.getLogger().warn("Cannot list scene scripts: {}", e.toString());
            }
        }
        Grasscutter.getLogger()
                .debug(
                        "Scene scripts: {} scenes with blocks, {} groups",
                        scenes.size(),
                        groups.size());
        return new SceneScriptIndex(scenes, groups, sceneRoot.getParent(), groupFiles);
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

    /**
     * Whether the named group's script may make notify names at run time (concatenation, shared
     * code, a notify from a variable); {@code true} too when the script cannot be read.
     */
    public boolean buildsNotifyNames(int groupId) {
        var file = this.groupFiles.get(groupId);
        if (file == null) return true;
        try {
            return BUILT_NAMES.matcher(Files.readString(file, StandardCharsets.ISO_8859_1)).find();
        } catch (IOException | RuntimeException e) {
            return true;
        }
    }

    /**
     * Whether any script can send this numeric quest notify: {@code TRUE} if some script under
     * {@code Scripts/} writes the name, {@code FALSE} if none does, {@code null} if the scripts
     * cannot be read. Only meaningful with {@link #buildsNotifyNames} false for the sending group.
     * Read once, on first use.
     */
    public Boolean sendsNotify(String name) {
        var literals = this.numericLiterals;
        if (literals == null) {
            synchronized (this) {
                literals = this.numericLiterals;
                if (literals == null) {
                    literals = readNumericLiterals(this.scriptRoot);
                    this.numericLiterals = literals;
                }
            }
        }
        if (literals.isEmpty()) return null;
        return literals.contains(name);
    }

    /**
     * Whether the group's script is only a stub that the resource pack generated from spawn data:
     * it places entities but has no triggers or functions, so it never sends a notify or reacts to
     * anything. False when the group has no script or it cannot be read.
     */
    public boolean isStub(int groupId) {
        var file = this.groupFiles.get(groupId);
        if (file == null) return false;
        try {
            var text = Files.readString(file, StandardCharsets.ISO_8859_1);
            return text.startsWith(STUB_HEADER) && !text.contains("function ");
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }

    /**
     * Whether any script under {@code Scripts/} writes this string as a literal: {@code TRUE} or
     * {@code FALSE}, {@code null} if the scripts cannot be read. Read once, on first use.
     */
    public Boolean mentions(String text) {
        var literals = this.stringLiterals;
        if (literals == null) {
            synchronized (this) {
                literals = this.stringLiterals;
                if (literals == null) {
                    literals = readLiterals(this.scriptRoot, STRING_LITERAL);
                    this.stringLiterals = literals;
                }
            }
        }
        if (literals.isEmpty()) return null;
        return literals.contains(text);
    }

    private static Set<String> readNumericLiterals(Path root) {
        return readLiterals(root, NUMERIC_LITERAL);
    }

    private static Set<String> readLiterals(Path root, Pattern pattern) {
        var out = new HashSet<String>();
        if (root == null || !Files.isDirectory(root)) return out;
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(file -> file.getFileName().toString().endsWith(".lua"))
                    .forEach(file -> addLiterals(file, pattern, out));
        } catch (IOException | RuntimeException e) {
            Grasscutter.getLogger().warn("Cannot read scripts: {}", e.toString());
            return new HashSet<>();
        }
        return out;
    }

    private static void addLiterals(Path file, Pattern pattern, Set<String> out) {
        try {
            var literal = pattern.matcher(Files.readString(file, StandardCharsets.ISO_8859_1));
            while (literal.find()) out.add(literal.group(1));
        } catch (IOException | RuntimeException ignored) {
            // An unreadable script names nothing.
        }
    }
}
