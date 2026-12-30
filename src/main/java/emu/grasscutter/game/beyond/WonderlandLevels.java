package emu.grasscutter.game.beyond;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.utils.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** The Wonderlands of the resources. A new file in the folder is a new Wonderland. */
public final class WonderlandLevels {
    private static final String FOLDER = "Server/Wonderlands";
    private static final List<String> COVERS = List.of("jpg", "png");
    private static final Map<Long, Path> covers = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<Long, Path> places = new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile Map<Long, WonderlandLevel> levels;

    private WonderlandLevels() {}

    public static Optional<WonderlandLevel> get(long guid) {
        return Optional.ofNullable(all().get(guid));
    }

    public static Map<Long, WonderlandLevel> all() {
        var loaded = levels;
        if (loaded == null) levels = loaded = load(FileUtils.getResourcePath(FOLDER));
        return loaded;
    }

    /** The picture that lies next to the file of the Wonderland. */
    public static Optional<Path> cover(long guid) {
        all();
        return Optional.ofNullable(covers.get(guid));
    }

    /** The Wonderlands everybody can play. One from the editor may still wait for that. */
    public static List<WonderlandLevel> playable() {
        return all().values().stream().filter(WonderlandLevels::isPlayable).toList();
    }

    public static boolean isPlayable(WonderlandLevel level) {
        return !level.editor() || file(level.guid(), "level").filter(Files::isRegularFile).isPresent();
    }

    /** The place of a file that belongs to a Wonderland, whether it exists or not. */
    static Optional<Path> file(long guid, String ending) {
        all();
        return Optional.ofNullable(places.get(guid))
                .map(file -> file.resolveSibling(baseName(file) + "." + ending));
    }

    private static String baseName(Path file) {
        return file.getFileName().toString().replaceFirst("\\.json$", "");
    }

    /** Puts a picture (jpg or png) next to the Wonderland, in place of the one before. */
    static synchronized void saveCover(long guid, byte[] picture, String ending)
            throws IOException {
        var file = file(guid, ending).orElseThrow(() -> new NoSuchFileException("" + guid));
        for (var other : COVERS) Files.deleteIfExists(file(guid, other).orElseThrow());
        Files.write(file, picture);
        reload();
    }

    /** Reads the folder again the next time a Wonderland is needed. */
    public static void reload() {
        levels = null;
    }

    /**
     * Writes a Wonderland somebody built in the game into the folder, ready to be shared. It keeps
     * its file when it has one, otherwise the name of the Wonderland becomes the name of the file.
     */
    static synchronized Path save(WonderlandLevel level) throws IOException {
        all();
        var folder = FileUtils.getResourcePath(FOLDER);
        Files.createDirectories(folder);
        var file = places.get(level.guid());
        if (file == null) file = freeFile(folder, level);
        Files.writeString(file, toJson(level));
        reload();
        return file;
    }

    /** Deletes the file of a Wonderland and its picture. */
    public static synchronized void delete(long guid) throws IOException {
        all();
        var cover = covers.remove(guid);
        if (cover != null) Files.deleteIfExists(cover);
        for (var ending : BeyondEditorLevels.ENDINGS) {
            var part = file(guid, ending);
            if (part.isPresent()) Files.deleteIfExists(part.get());
        }
        var file = places.remove(guid);
        if (file != null) Files.deleteIfExists(file);
        reload();
    }

    static Path freeFile(Path folder, WonderlandLevel level) {
        var name =
                level.name()
                        .toLowerCase(Locale.ROOT)
                        .replaceAll("[^a-z0-9]+", "_")
                        .replaceAll("^_+|_+$", "");
        if (name.length() > 40) name = name.substring(0, 40);
        if (name.isEmpty()) name = "wonderland";
        var file = folder.resolve(name + ".json");
        for (int number = 2; Files.exists(file); number++)
            file = folder.resolve(name + "_" + number + ".json");
        return file;
    }

    /** The text of a file, with the numbers of a place in one line. */
    static String toJson(WonderlandLevel level) {
        return java.util.regex.Pattern.compile("\\[[-\\d.,\\sE]*]")
                        .matcher(JsonUtils.encode(level))
                        .replaceAll(match -> match.group().replaceAll("\\s+", "").replace(",", ", "))
                + "\n";
    }

    static Map<Long, WonderlandLevel> load(Path folder) {
        if (!Files.isDirectory(folder)) return Map.of();
        var result = new TreeMap<Long, WonderlandLevel>();
        try (var files = Files.newDirectoryStream(folder, "*.json")) {
            for (var file : files) {
                try {
                    var level = JsonUtils.loadToClass(file, WonderlandLevel.class);
                    var problem = level == null ? "the file is empty" : level.problem();
                    if (problem == null && result.putIfAbsent(level.guid(), level) != null)
                        problem = "another file has the same guid";
                    if (problem != null)
                        Grasscutter.getLogger()
                                .warn("Wonderland {} is left out: {}", file.getFileName(), problem);
                    else {
                        places.put(level.guid(), file);
                        findCover(file).ifPresent(cover -> covers.put(level.guid(), cover));
                    }
                } catch (IOException | RuntimeException e) {
                    Grasscutter.getLogger()
                            .warn("Wonderland {} cannot be read", file.getFileName(), e);
                }
            }
        } catch (IOException e) {
            Grasscutter.getLogger().warn("Cannot read {}", FOLDER, e);
        }
        return Collections.unmodifiableMap(result);
    }

    private static Optional<Path> findCover(Path file) {
        for (var ending : COVERS) {
            var cover = file.resolveSibling(baseName(file) + "." + ending);
            if (Files.isRegularFile(cover)) return Optional.of(cover);
        }
        return Optional.empty();
    }
}
