package emu.grasscutter.server.http.handlers;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.beyond.*;
import emu.grasscutter.utils.*;
import io.javalin.http.*;
import java.io.IOException;
import java.util.*;

/**
 * The page the level editor opens for the name, the texts and the picture of an uploaded level. The
 * game adds the number of the level and the key of the player to the address.
 */
final class WonderlandInfoPage {
    private static final int MAX_PICTURE = 4 << 20;
    private static final int MAX_NAME = 40;
    private static final int MAX_INTRO = 80;
    private static final int MAX_DESCRIPTION = 1000;

    private record Texts(String name, String intro, String description, String category) {}

    private record Category(String id, String name) {}

    private record Page(Texts texts, List<Category> categories, String cover) {}

    private WonderlandInfoPage() {}

    static void answer(Context ctx) throws IOException {
        var call = ctx.path().substring(ctx.path().lastIndexOf('/') + 1);
        if (ctx.method() == HandlerType.GET && call.endsWith(".html")) {
            ctx.contentType("text/html; charset=utf-8")
                    .result(FileUtils.readResource("/html/wonderland_info.html"));
            return;
        }
        var level = level(ctx);
        if (level.isEmpty()) {
            ctx.status(HttpStatus.FORBIDDEN);
            return;
        }
        switch (call) {
            case "data" -> ctx.contentType("application/json")
                    .result(JsonUtils.encode(page(level.get(), ctx.queryParam("lang"))));
            case "texts" -> saveTexts(ctx, level.get());
            case "picture" -> savePicture(ctx, level.get());
            default -> ctx.status(HttpStatus.NOT_FOUND);
        }
    }

    /** The level of the address, when it belongs to the player with the key. */
    private static Optional<WonderlandLevel> level(Context ctx) {
        var key = ctx.queryParam("authkey");
        var guid = ctx.queryParam("level");
        if (key == null || guid == null || !guid.matches("\\d{1,19}")) return Optional.empty();
        var player = BeyondWebKeys.player(key);
        return player.isEmpty()
                ? Optional.empty()
                : BeyondEditorLevels.own(player.getAsInt(), Long.parseUnsignedLong(guid));
    }

    private static Page page(WonderlandLevel level, String language) {
        var categories =
                WonderlandCategories.all().stream()
                        .map(
                                name ->
                                        new Category(
                                                name,
                                                WonderlandCategories.translate(name, language)))
                        .toList();
        return new Page(
                new Texts(level.name(), level.intro(), level.description(), level.category()),
                categories,
                WonderlandLevels.cover(level.guid()).isPresent() ? "" + level.guid() : null);
    }

    private static void saveTexts(Context ctx, WonderlandLevel level) throws IOException {
        var texts = read(ctx.body());
        if (texts == null) {
            ctx.status(HttpStatus.BAD_REQUEST);
            return;
        }
        BeyondEditorLevels.describe(
                level, texts.name, texts.intro, texts.description, texts.category);
    }

    /** The texts without the signs the game would take for its own formatting, or null. */
    private static Texts read(String json) {
        try {
            var texts = JsonUtils.decode(json, Texts.class);
            if (texts == null || !WonderlandCategories.all().contains(texts.category)) return null;
            var name = clean(texts.name, MAX_NAME);
            if (name.isEmpty()) return null;
            return new Texts(
                    name,
                    clean(texts.intro, MAX_INTRO),
                    clean(texts.description, MAX_DESCRIPTION),
                    texts.category);
        } catch (RuntimeException e) {
            Grasscutter.getLogger().debug("Unreadable texts for a Wonderland", e);
            return null;
        }
    }

    static String clean(String text, int length) {
        if (text == null) return "";
        var clean = text.replaceAll("[<>{}]", "").strip();
        return clean.length() > length ? clean.substring(0, length) : clean;
    }

    private static void savePicture(Context ctx, WonderlandLevel level) throws IOException {
        var picture = ctx.bodyInputStream().readNBytes(MAX_PICTURE + 1);
        var ending = kind(picture);
        if (picture.length > MAX_PICTURE) ctx.status(HttpStatus.CONTENT_TOO_LARGE);
        else if (ending == null) ctx.status(HttpStatus.BAD_REQUEST);
        else BeyondEditorLevels.saveCover(level, picture, ending);
    }

    /** The ending for a picture, null when it is none of the two kinds the game can show. */
    static String kind(byte[] file) {
        if (file.length > 3 && (file[0] & 0xff) == 0xff && (file[1] & 0xff) == 0xd8) return "jpg";
        if (file.length > 8 && (file[0] & 0xff) == 0x89 && file[1] == 'P' && file[2] == 'N')
            return "png";
        return null;
    }
}
