package emu.grasscutter.game.beyond;

import com.google.gson.annotations.SerializedName;
import com.google.gson.stream.JsonReader;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.utils.*;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** The game's own building blocks for Wonderlands, with their names and sizes. */
public final class WonderlandBlocks {
    /** A block. Size and middle belong to the box around it, seen from its origin. */
    public record Block(int id, String model, long nameHash, float[] size, float[] middle) {
        float bottom() {
            return this.middle[1] - this.size[1] / 2;
        }

        float top() {
            return this.middle[1] + this.size[1] / 2;
        }
    }

    private record ListRow(
            String icon,
            @SerializedName("PCBOCFODKAN") int baseId,
            @SerializedName("nameTextMapHash") long nameHash) {}

    private record BaseRow(
            int id,
            int gadgetId,
            @SerializedName("NKBCNDOJMFH") float[] size,
            @SerializedName("FKOPKIMAPPC") float[] middle) {}

    private static final float STEP = 0.7f;

    /** From the next number on the tables give up to four different blocks the same number. */
    private static final int LAST_BLOCK = 80900925;

    /** Parts that are no official block: their file has the English name and the size. */
    private record Part(int id, String name, float[] size, float[] middle) {}

    private static volatile Map<Integer, Block> blocks;
    private static final Map<String, Map<Long, String>> names = new ConcurrentHashMap<>();

    private WonderlandBlocks() {}

    public static Optional<Block> get(int id) {
        return Optional.ofNullable(all().get(id));
    }

    /** Whether somebody stands on the object. */
    static boolean isOn(WonderlandLevel.Placed object, emu.grasscutter.game.world.Position feet) {
        var block = get(object.id()).orElse(null);
        if (block == null) return false;
        double yaw = Math.toRadians(object.rot() == null ? 0 : object.rot()[1]);
        double x = feet.getX() - object.pos()[0];
        double z = feet.getZ() - object.pos()[2];
        double right = x * Math.cos(yaw) - z * Math.sin(yaw) - block.middle[0];
        double ahead = x * Math.sin(yaw) + z * Math.cos(yaw) - block.middle[2];
        return Math.abs(right) <= block.size[0] / 2
                && Math.abs(ahead) <= block.size[2] / 2
                && Math.abs(feet.getY() - object.pos()[1] - block.top()) <= STEP;
    }

    /** The blocks with all the words in their name or in the name of their model. */
    public static List<Block> search(String text, String language) {
        var words = text.toLowerCase(Locale.ROOT).trim().split("\\s+");
        return all().values().stream()
                .filter(
                        block -> {
                            var all =
                                    (name(block, "EN") + " " + name(block, language) + " " + block.model)
                                            .toLowerCase(Locale.ROOT);
                            return Arrays.stream(words).allMatch(all::contains);
                        })
                .toList();
    }

    /** The name in a language like "EN" or "DE". */
    public static String name(Block block, String language) {
        var name = names.computeIfAbsent(language, WonderlandBlocks::loadNames).get(block.nameHash);
        if (name != null) return name;
        return language.equals("EN") ? block.model : name(block, "EN");
    }

    private static Map<Integer, Block> all() {
        var loaded = blocks;
        if (loaded == null) blocks = loaded = load();
        return loaded;
    }

    private static Map<Integer, Block> load() {
        var result = new TreeMap<Integer, Block>();
        try {
            var bases = new HashMap<Integer, BaseRow>();
            for (var row : JsonUtils.loadToList(excel("BeyondGadgetBase"), BaseRow.class))
                bases.put(row.id, row);
            for (var row : JsonUtils.loadToList(excel("BeyondGadgetList"), ListRow.class)) {
                var base = bases.get(row.baseId);
                if (base == null || base.size == null || base.size.length != 3) continue;
                if (base.gadgetId > LAST_BLOCK) continue;
                var middle = base.middle == null || base.middle.length != 3 ? new float[3] : base.middle;
                var model = row.icon == null ? "" : row.icon.replaceFirst(".*_Gadget_", "");
                result.putIfAbsent(
                        base.gadgetId,
                        new Block(base.gadgetId, model, row.nameHash, base.size, middle));
            }
            var parts = FileUtils.getResourcePath("Server/wonderland_parts.json");
            if (Files.isRegularFile(parts))
                for (var part : JsonUtils.loadToList(parts, Part.class))
                    result.put(part.id, new Block(part.id, part.name, 0, part.size, part.middle));
        } catch (IOException | RuntimeException e) {
            Grasscutter.getLogger().warn("Cannot read the blocks for Wonderlands", e);
        }
        return result;
    }

    static java.nio.file.Path excel(String name) {
        return FileUtils.getResourcePath("ExcelBinOutput/" + name + "ExcelConfigData.json");
    }

    private static Map<Long, String> loadNames(String language) {
        var wanted = new HashSet<Long>();
        all().values().forEach(block -> wanted.add(block.nameHash));
        return texts(wanted, language);
    }

    /** The texts with these hashes in a language like "EN". The whole file is large. */
    static Map<Long, String> texts(Set<Long> wanted, String language) {
        var result = new HashMap<Long, String>();
        var file = FileUtils.getResourcePath("TextMap/TextMap" + language + ".json");
        if (!Files.isRegularFile(file)) return result;
        try (var reader = new JsonReader(Files.newBufferedReader(file))) {
            reader.beginObject();
            while (reader.hasNext()) {
                long hash = Long.parseLong(reader.nextName());
                if (wanted.contains(hash)) result.put(hash, reader.nextString());
                else reader.skipValue();
            }
        } catch (IOException | RuntimeException e) {
            Grasscutter.getLogger().warn("Cannot read the texts for Wonderlands in {}", language, e);
        }
        return result;
    }
}
