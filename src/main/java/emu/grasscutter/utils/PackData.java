package emu.grasscutter.utils;

import emu.grasscutter.Grasscutter;
import java.io.IOException;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Game data that moved from {@code data/} to the resource pack.
 *
 * <p>Servers that were updated still have the files of older releases in {@code data/}. Those give
 * way to the resource pack, but a file its owner has changed keeps winning, as in the rest of
 * {@code data/}. The checksums of the files in all releases up to v7.3.0-12 tell the two apart.
 */
public final class PackData {
    private static final Map<String, Set<String>> RELEASED =
            Map.of(
                    "Spawns.json",
                    Set.of("b54f1d65d250de74a8ed780993a5c423a0059c6b32642ddce8a9551fb6859d57"),
                    "GadgetSpawns.json",
                    Set.of("5736d13ed8ae0dfe02f85e8d3602ee4c4e02345236e18efc2659888d03408a26"),
                    "ChestDrop.json",
                    Set.of("71a5190f079d74513866b945095277e478465397a4b1e1ac3c1adf0d26322f79"),
                    "DungeonDrop.json",
                    Set.of(
                            "071cc14d01a0ea730eecfca575568ff924a3b485d06a706c8d572410788c17c9",
                            "1d897e22dcdaad37b3dac3a290e295ae946bced763105da106a04b90a53dc9e4",
                            "b95103f25da8bf77cc6783ea1c913c0156831e031936c053ef009c959e92d8b7"),
                    "boss-drop-tags.json",
                    Set.of("e76518de15dbac813f857139a1d2294d09000707faa9383e5bd06ea05a0c4638"),
                    "nodkrai_explore_points.json",
                    Set.of("cadaaf4d9ca226a045bbaad42a49786a0558e18f41351994c68371b8813bc429"),
                    "region_explore_points.json",
                    Set.of("0d1174f6f55ee48aea4e3a75e56fba45d882adb58c16fc7c5b0995cf6ce3e95f"),
                    "specialty_materials_points.json",
                    Set.of("a4bcac751ea9156ec1b81fa3a7c931777a6a5a6ce25c3e328f23ec242e1518ab"));

    /** Which files in data/ are untouched, by path and time of the last change. */
    private static final Map<String, Boolean> CHECKED = new ConcurrentHashMap<>();

    private PackData() {}

    static boolean has(String name) {
        return RELEASED.containsKey(name);
    }

    /** The file to read, or null if neither the pack nor data/ has it. */
    static Path choose(String name, Path pack, Path data) {
        boolean inPack = Files.isRegularFile(pack);
        if (!Files.isRegularFile(data)) return inPack ? pack : null;
        return inPack && isAsReleased(name, data) ? pack : data;
    }

    private static boolean isAsReleased(String name, Path data) {
        try {
            return CHECKED.computeIfAbsent(
                    data.toAbsolutePath() + "@" + Files.getLastModifiedTime(data).toMillis(),
                    key -> {
                        boolean released = RELEASED.get(name).contains(sha256(data));
                        Grasscutter.getLogger()
                                .info(
                                        released
                                                ? "{} is not read any more, the resource pack has"
                                                        + " it now. You can delete it."
                                                : "{} was changed on this server and is used"
                                                        + " instead of the one in the resource"
                                                        + " pack.",
                                        data);
                        return released;
                    });
        } catch (IOException exception) {
            return false;
        }
    }

    private static String sha256(Path file) {
        try (var in = Files.newInputStream(file)) {
            var digest = MessageDigest.getInstance("SHA-256");
            var buffer = new byte[1 << 16];
            for (int n; (n = in.read(buffer)) > 0; ) digest.update(buffer, 0, n);
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException | NoSuchAlgorithmException exception) {
            return "";
        }
    }
}
