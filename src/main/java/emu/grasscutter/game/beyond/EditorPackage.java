package emu.grasscutter.game.beyond;

import com.google.gson.*;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.server.game.ClientVersion;
import emu.grasscutter.utils.FileUtils;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.function.Consumer;

/**
 * The package with the Miliastra Sandbox, which the level editor of the game needs on the PC of
 * every player. When it lies in data/editor/, the launcher of the players fetches it from here. The
 * package contains programs, so only the known original is ever handed out.
 */
public final class EditorPackage {
    /** The package that belongs to {@link ClientVersion#SANDBOX}. */
    private static final String SHA256 =
            "9aad52579521c225070fe467e9bd32d294c412c276cc37630e9a1d0a151d18d8";

    private static final long SIZE = 548373321;

    private static final String OFFER =
            "https://sg-hyp-api.hoyoverse.com/hyp/hyp-connect/api/getWPFPackages"
                    + "?launcher_id=VYTpXlbWo8&game_ids[]=gopR6Cufr3";

    public static final EditorPackage INSTANCE =
            new EditorPackage(
                    FileUtils.getDataUserPath("editor"), ClientVersion.SANDBOX, SHA256, SIZE);

    private record Checked(Path file, FileTime changed, boolean good) {}

    private final Path folder;
    private final String version;
    private final String sha256;
    private final long size;
    private final Map<Path, Checked> checked = new HashMap<>();
    private boolean loading;

    EditorPackage(Path folder, String version, String sha256, long size) {
        this.folder = folder;
        this.version = version;
        this.sha256 = sha256;
        this.size = size;
    }

    public Path folder() {
        return this.folder;
    }

    public String version() {
        return this.version;
    }

    /** The original package, whatever the admin has called the file. */
    public synchronized Optional<Path> file() {
        if (!Files.isDirectory(this.folder)) return Optional.empty();
        try (var files = Files.newDirectoryStream(this.folder, "*.zip")) {
            for (var file : files) if (this.isOriginal(file)) return Optional.of(file);
        } catch (IOException e) {
            Grasscutter.getLogger().warn("Cannot read {}", this.folder, e);
        }
        return Optional.empty();
    }

    private boolean isOriginal(Path file) throws IOException {
        if (!Files.isRegularFile(file) || Files.size(file) != this.size) return false;
        var changed = Files.getLastModifiedTime(file);
        var before = this.checked.get(file);
        if (before == null || !before.changed().equals(changed)) {
            before = new Checked(file, changed, sha256(file).equals(this.sha256));
            this.checked.put(file, before);
            if (!before.good())
                Grasscutter.getLogger()
                        .warn("{} is not the original editor package, it is not handed out", file);
        }
        return before.good();
    }

    private static String sha256(Path file) throws IOException {
        try (var in = new DigestInputStream(Files.newInputStream(file), digest())) {
            in.transferTo(OutputStream.nullOutputStream());
            return HexFormat.of().formatHex(in.getMessageDigest().digest());
        }
    }

    private static MessageDigest digest() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** What the launcher has to know before it loads the package. */
    public Optional<String> describe() {
        if (this.file().isEmpty()) return Optional.empty();
        var info = new JsonObject();
        info.addProperty("version", this.version);
        info.addProperty("size", this.size);
        info.addProperty("sha256", this.sha256);
        return Optional.of(info.toString());
    }

    /** Loads the package from its official address. Takes a while. */
    public void download(Consumer<String> say) {
        synchronized (this) {
            if (this.loading) {
                say.accept("The editor package is already being loaded.");
                return;
            }
            this.loading = true;
        }
        try {
            if (this.file().isPresent()) {
                say.accept("The editor package is already there: " + this.file().get());
                return;
            }
            this.load(say);
        } catch (IOException | JsonParseException | IllegalStateException e) {
            say.accept("The editor package could not be loaded: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            synchronized (this) {
                this.loading = false;
            }
        }
    }

    private void load(Consumer<String> say) throws IOException, InterruptedException {
        Files.createDirectories(this.folder);
        if (Files.getFileStore(this.folder).getUsableSpace() < 2 * this.size)
            throw new IOException("there is not enough space on the disk");
        try (var http =
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(20))
                        .followRedirects(HttpClient.Redirect.NORMAL)
                        .build()) {
            var offer =
                    http.send(
                            HttpRequest.newBuilder(URI.create(OFFER.replace("[]", "%5B%5D")))
                                    .timeout(Duration.ofSeconds(30))
                                    .build(),
                            HttpResponse.BodyHandlers.ofString());
            var address = address(offer.body(), this.version);
            if (address.isEmpty())
                throw new IOException(
                        "version " + this.version + " is no longer offered at the official address");
            say.accept("Loading the editor package, " + this.size / 1_000_000 + " MB ...");
            var part = this.folder.resolve("package.part");
            try {
                http.send(
                        HttpRequest.newBuilder(address.get()).build(),
                        HttpResponse.BodyHandlers.ofFile(part));
                if (Files.size(part) != this.size || !sha256(part).equals(this.sha256))
                    throw new IOException("what was loaded is not the original package");
                Files.move(
                        part,
                        this.folder.resolve("BeyondAssets_" + this.version + ".zip"),
                        StandardCopyOption.REPLACE_EXISTING);
            } finally {
                Files.deleteIfExists(part);
            }
        }
        say.accept("The editor package is there. The players get it from this server now.");
    }

    /** Where the official launcher finds the package of this version. */
    static Optional<URI> address(String offer, String version) {
        var data = JsonParser.parseString(offer).getAsJsonObject().getAsJsonObject("data");
        if (data == null || !data.has("wpf_packages")) return Optional.empty();
        for (var entry : data.getAsJsonArray("wpf_packages")) {
            var found = entry.getAsJsonObject().getAsJsonObject("wpf_package");
            if (!found.get("version").getAsString().equals(version)) continue;
            var address = URI.create(found.get("url").getAsString());
            if ("https".equals(address.getScheme())) return Optional.of(address);
        }
        return Optional.empty();
    }
}
