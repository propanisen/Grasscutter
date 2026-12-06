package emu.grasscutter.game.world;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.data.GameData;
import emu.grasscutter.data.excels.GatherData;
import emu.grasscutter.utils.FileUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.IntUnaryOperator;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Every oculus of the open world, read once from the scene group scripts.
 *
 * <p>An oculus is a group gadget whose gather item is a {@code MATERIAL_ELEM_CRYSTAL}: either
 * through its gather point type (Anemoculi, Geoculi, Electroculi) or through the gadget itself (the
 * later regions). The bundled spawn lists hold no oculus the scripts do not have.
 */
public final class OculusIndex {
    /** One oculus in a scene group. */
    public record Oculus(
            int sceneId, int groupId, int configId, int gadgetId, int itemId, Position pos) {
        public String key() {
            return sceneId + ":" + groupId + ":" + configId;
        }

        public String region() {
            return OculusIndex.region(itemId);
        }
    }

    /**
     * Regions by oculus item. The game data has no names for them; the gadget names give the
     * element or place: WindCrystal, RockCrystal, Ljxs (Dragonspine), ElectricCrystal, Cyjy and
     * LuminousShard (the Chasm), GrassCrystal, WaterCrystal, NataCrystal, MoonCrystal and
     * ZhidongCrystal.
     */
    private static final Map<String, Set<Integer>> REGIONS = new LinkedHashMap<>();

    static {
        REGIONS.put("mondstadt", Set.of(107001));
        REGIONS.put("liyue", Set.of(107003));
        REGIONS.put("dragonspine", Set.of(107010, 107011));
        REGIONS.put("inazuma", Set.of(107014));
        REGIONS.put("chasm", Set.of(107016, 101644));
        REGIONS.put("sumeru", Set.of(107017));
        REGIONS.put("fontaine", Set.of(107023));
        REGIONS.put("natlan", Set.of(107028));
        REGIONS.put("nodkrai", Set.of(107030));
        REGIONS.put("snezhnaya", Set.of(107035));
    }

    static final String OTHER = "other";

    private static final Pattern GROUP_FILE = Pattern.compile("scene(\\d+)_group(\\d+)\\.lua");
    private static final Pattern GADGET =
            Pattern.compile(
                    "config_id\\s*=\\s*(\\d+),\\s*gadget_id\\s*=\\s*(\\d+),\\s*pos\\s*=\\s*\\{\\s*"
                            + "x\\s*=\\s*(-?[\\d.]+),\\s*y\\s*=\\s*(-?[\\d.]+),\\s*z\\s*=\\s*(-?[\\d.]+)");
    private static final Pattern POINT_TYPE = Pattern.compile("point_type\\s*=\\s*(\\d+)");

    private static volatile List<Oculus> all;

    private OculusIndex() {}

    /** Region names in their order, without {@code other}. */
    public static List<String> regions() {
        return List.copyOf(REGIONS.keySet());
    }

    static String region(int itemId) {
        for (var entry : REGIONS.entrySet()) {
            if (entry.getValue().contains(itemId)) return entry.getKey();
        }
        return OTHER;
    }

    /** All oculi of the open world scenes. Reads the scripts on the first call. */
    public static List<Oculus> all() {
        var oculi = all;
        if (oculi == null) {
            synchronized (OculusIndex.class) {
                if (all == null) all = load(FileUtils.getScriptPath("Scene"));
                oculi = all;
            }
        }
        return oculi;
    }

    static List<Oculus> load(Path sceneRoot) {
        var byPoint = new HashMap<Integer, Integer>();
        var byGadget = new HashMap<Integer, Integer>();
        for (GatherData gather : GameData.getGatherDataMap().values()) {
            if (!OpenWorldSpawnHelper.isPermanentGather(gather.getItemId())) continue;
            byPoint.put(gather.getId(), gather.getItemId());
            byGadget.put(gather.getGadgetId(), gather.getItemId());
        }
        var oculi = new ArrayList<Oculus>();
        if (byPoint.isEmpty() || !Files.isDirectory(sceneRoot)) return oculi;
        try (Stream<Path> files = Files.walk(sceneRoot, 2)) {
            files.forEach(file -> {
                var name = GROUP_FILE.matcher(file.getFileName().toString());
                if (!name.matches()) return;
                int sceneId = Integer.parseInt(name.group(1));
                // Open world scenes only, as gather records are kept for those.
                if (sceneId <= 0 || sceneId >= 2000) return;
                int groupId = Integer.parseInt(name.group(2));
                try {
                    for (var line : Files.readAllLines(file)) {
                        var oculus =
                                parse(
                                        sceneId,
                                        groupId,
                                        line,
                                        point -> byPoint.getOrDefault(point, 0),
                                        gadget -> byGadget.getOrDefault(gadget, 0));
                        if (oculus != null) oculi.add(oculus);
                    }
                } catch (IOException | RuntimeException e) {
                    Grasscutter.getLogger()
                            .debug("Oculus index skipped {}: {}", file, e.toString());
                }
            });
        } catch (IOException e) {
            Grasscutter.getLogger().warn("Oculus index failed: {}", e.toString());
        }
        Grasscutter.getLogger().info("Oculus index: {} oculi in the scene scripts.", oculi.size());
        return Collections.unmodifiableList(oculi);
    }

    /** The oculus a gadget line of a group script describes, or null. */
    static Oculus parse(
            int sceneId,
            int groupId,
            String line,
            IntUnaryOperator itemByPoint,
            IntUnaryOperator itemByGadget) {
        if (!line.contains("gadget_id")) return null;
        var gadget = GADGET.matcher(line);
        if (!gadget.find()) return null;
        int gadgetId = Integer.parseInt(gadget.group(2));
        var point = POINT_TYPE.matcher(line);
        int itemId = point.find() ? itemByPoint.applyAsInt(Integer.parseInt(point.group(1))) : 0;
        if (itemId <= 0) itemId = itemByGadget.applyAsInt(gadgetId);
        if (itemId <= 0) return null;
        return new Oculus(
                sceneId,
                groupId,
                Integer.parseInt(gadget.group(1)),
                gadgetId,
                itemId,
                new Position(
                        Float.parseFloat(gadget.group(3)),
                        Float.parseFloat(gadget.group(4)),
                        Float.parseFloat(gadget.group(5))));
    }
}
