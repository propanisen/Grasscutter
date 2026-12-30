package emu.grasscutter.server.http.handlers;

import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.MessageLite;
import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.beyond.*;
import emu.grasscutter.net.proto.MiliastraWeb.*;
import emu.grasscutter.net.proto.MiliastraWebAnswerOuterClass.MiliastraWebAnswer;
import emu.grasscutter.server.http.Router;
import io.javalin.config.RoutesConfig;
import io.javalin.http.Context;
import io.javalin.http.HandlerType;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.util.*;
import java.util.regex.Pattern;

/**
 * The web services of Miliastra Wonderland: the game loads its lists of Wonderlands over HTTP, from
 * addresses given in the region answer. The lists show the Wonderlands of the resources.
 */
public final class MiliastraWebHandler implements Router {
    public static final String PATH = "/miliastra";

    /** The game only asks for its lists after it got a token. Nothing here checks it. */
    private static final String TOKEN =
            "{\"retcode\":0,\"message\":\"OK\",\"data\":{\"ugc_token\":\"grasscutter\",\"expire\":86400}}";

    /** The files of a level: ".../level/GUID/VERSION", ".../cover/GUID". */
    private static final Pattern FILE =
            Pattern.compile(".*/(level|cover)/(\\d{1,19})(?:/\\d+)?");

    private static final Pattern UPLOAD = Pattern.compile(".*/upload/([0-9a-f]{32})");

    private static final int MAX_ADDRESSES = 1000;

    /** The address under which each player reaches this service, by the player's own address. */
    private static final Map<String, String> ADDRESSES =
            Collections.synchronizedMap(
                    new LinkedHashMap<>() {
                        @Override
                        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
                            return this.size() > MAX_ADDRESSES;
                        }
                    });

    private static volatile String lastAddress = "";

    @Override
    public void applyRoutes(RoutesConfig routes) {
        this.allRoutes(routes, PATH + "/<path>", MiliastraWebHandler::answer);
    }

    /** The address of this service for a player who has already loaded a list from it. */
    public static String address(InetSocketAddress player) {
        var known =
                player == null || player.getAddress() == null
                        ? null
                        : ADDRESSES.get(player.getAddress().getHostAddress());
        return known == null ? lastAddress : known;
    }

    private static void answer(Context ctx) throws IOException {
        var address = ctx.scheme() + "://" + ctx.host() + PATH;
        lastAddress = address;
        ADDRESSES.put(ctx.ip(), address);

        var file = FILE.matcher(ctx.path());
        var upload = UPLOAD.matcher(ctx.path());
        if (upload.matches()) {
            editorFile(ctx, upload.group(1));
        } else if (file.matches()) {
            sendFile(ctx, file.group(1), Long.parseUnsignedLong(file.group(2)));
        } else if (ctx.path().contains("/infopage/")) {
            WonderlandInfoPage.answer(ctx);
        } else if (ctx.path().endsWith("/ugc_token")) {
            ctx.contentType("application/json").result(TOKEN);
        } else {
            Grasscutter.getLogger()
                    .debug("Miliastra web {} {}", ctx.path(), HexFormat.of().formatHex(ctx.bodyAsBytes()));
            ctx.contentType("application/octet-stream")
                    .result(answer(ctx.path(), ctx.bodyAsBytes(), address));
        }
    }

    /** A file of the editor. The game loads the level of a test play from here again. */
    private static void editorFile(Context ctx, String key) throws IOException {
        if (ctx.method() == HandlerType.GET) {
            var file = BeyondEditorFiles.file(key);
            if (file.isPresent()) ctx.contentType("application/octet-stream").result(file.get());
            else ctx.status(404);
            return;
        }
        var file = ctx.bodyInputStream().readNBytes(BeyondEditorFiles.MAX_SIZE + 1);
        if (file.length > BeyondEditorFiles.MAX_SIZE) ctx.status(413);
        else if (!BeyondEditorFiles.store(key, file)) ctx.status(404);
        Grasscutter.getLogger()
                .debug("File of the level editor: {} {}, {} bytes", ctx.method(), ctx.contentType(), file.length);
    }

    private static void sendFile(Context ctx, String kind, long guid) throws IOException {
        var level = WonderlandLevels.get(guid).or(() -> BeyondBuildSystem.draft(guid));
        var cover = WonderlandLevels.cover(guid);
        if (level.isEmpty() || kind.equals("cover") && cover.isEmpty()) {
            ctx.status(404);
            return;
        }
        ctx.contentType("application/octet-stream");
        switch (kind) {
            case "level" -> ctx.result(BeyondLevelSystem.playFile(level.get()));
            default -> ctx.contentType(
                            cover.get().toString().endsWith(".png") ? "image/png" : "image/jpeg")
                    .result(Files.readAllBytes(cover.get()));
        }
    }

    /** The answer of the service with the given path. */
    static byte[] answer(String path, byte[] request, String address) {
        var service = path.substring(path.lastIndexOf('/') + 1);
        MessageLite data = null;
        try {
            switch (service) {
                case "search" -> {
                    return search(_WonderlandSearchReq.parseFrom(request), address);
                }
                case "index" -> data = index(_WonderlandIndexReq.parseFrom(request), address);
                case "list" -> data = editorList(_WonderlandEditorListReq.parseFrom(request), address);
                case "detail" -> data = detail(_WonderlandDetailReq.parseFrom(request), address);
                default -> {}
            }
        } catch (InvalidProtocolBufferException e) {
            Grasscutter.getLogger().debug("Unreadable question for Wonderlands: {}", path, e);
        }
        var answer = MiliastraWebAnswer.newBuilder().setMessage("OK");
        var bytes = data == null ? ByteString.EMPTY : data.toByteString();
        answer.setRequestId("0").setData(bytes);
        return answer.build().toByteArray();
    }

    private static _WonderlandEditorList editorList(
            _WonderlandEditorListReq request, String address) {
        var list = _WonderlandEditorList.newBuilder();
        for (var key : request.getKeyListList()) {
            var level = WonderlandLevels.get(key.getGuid()).orElse(null);
            if (level == null) continue;
            list.addEntryList(
                    _WonderlandEditorEntry.newBuilder()
                            .setGuid(level.guid())
                            .setName(level.name())
                            .setCover(cover(level, address))
                            .setStatus(3)
                            .setNumbers(_WonderlandNumbers.newBuilder().setGuid(level.guid()))
                            .setCategory(
                                    WonderlandCategories.translate(
                                            level.category(), request.getLanguage()))
                            .setMode(1)
                            .setLength(1));
        }
        return list.build();
    }

    private static _WonderlandIndex index(_WonderlandIndexReq request, String address) {
        var levels = newestFirst();
        var cards = levels.stream().map(level -> card(level, address, request.getLanguage())).toList();
        var list = _WonderlandList.newBuilder().addAllCardList(cards).build();
        var featured = _WonderlandFeatureList.newBuilder();
        for (var level : levels)
            featured.addFeatureList(
                    _WonderlandFeature.newBuilder()
                            .setPage(page(level, address, request.getLanguage())));
        // Without the popular ones the game says that loading failed, even when there are none.
        return _WonderlandIndex.newBuilder()
                .setFeatured(featured)
                .setPopular(list)
                .setMonthly(list)
                .setFresh(list)
                .build();
    }

    private static byte[] search(_WonderlandSearchReq request, String address) {
        var result = _WonderlandSearch.newBuilder().setPage(Math.max(1, request.getPage()));
        // All of them fit on the first page.
        if (request.getPage() <= 1)
            newestFirst().stream()
                    .filter(level -> isWanted(level, request))
                    .forEach(
                            level ->
                                    result.addCardList(card(level, address, request.getLanguage())));
        return _WonderlandSearchAnswer.newBuilder()
                .setMessage("OK")
                .setSearchName(request.getSearchName())
                .setData(result)
                .build()
                .toByteArray();
    }

    private static boolean isWanted(WonderlandLevel level, _WonderlandSearchReq request) {
        for (var filter : request.getFilterListList()) {
            var chosen = filter.getChoiceListList().stream().map(_WonderlandChoice::getId).toList();
            if (!WonderlandCategories.matches(level, filter.getKind(), chosen)) return false;
        }
        var word = request.getKeyword().toLowerCase(Locale.ROOT).trim();
        if (word.isEmpty() || word.equals(String.valueOf(level.guid()))) return true;
        var texts =
                String.join(
                        "\n",
                        level.name(),
                        text(level.author()),
                        text(level.category()),
                        text(level.intro()),
                        level.tags() == null ? "" : String.join("\n", level.tags()));
        return texts.toLowerCase(Locale.ROOT).contains(word);
    }

    private static List<WonderlandLevel> newestFirst() {
        return WonderlandLevels.playable().stream()
                .sorted(
                        Comparator.comparingLong(WonderlandLevel::publishTime)
                                .reversed()
                                .thenComparing(WonderlandLevel::name))
                .toList();
    }

    private static _WonderlandCard card(WonderlandLevel level, String address, String language) {
        return _WonderlandCard.newBuilder()
                .setGuid(level.guid())
                .setName(level.name())
                .setCover(cover(level, address))
                .setCategory(WonderlandCategories.translate(level.category(), language))
                .setLength(1)
                .setSource(2)
                .setExtra(_WonderlandCardExtra.getDefaultInstance())
                .setMode(1)
                .build();
    }

    private static _WonderlandDetail detail(_WonderlandDetailReq request, String address) {
        long guid = request.getGuid();
        var level = WonderlandLevels.get(guid).orElse(null);
        if (level == null) return null;
        return _WonderlandDetail.newBuilder()
                .setGuid(guid)
                .setNumbers(
                        _WonderlandNumbers.newBuilder()
                                .setGuid(guid)
                                .setAverageSeconds(BeyondLevelSystem.averageSeconds(guid)))
                .setPage(page(level, address, request.getLanguage()))
                .build();
    }

    private static _WonderlandPage page(WonderlandLevel level, String address, String language) {
        var page =
                _WonderlandPage.newBuilder()
                        .setGuid(level.guid())
                        .setName(level.name())
                        .setCover(cover(level, address))
                        .setIntro(text(level.intro()))
                        .setDescription(text(level.description()))
                        .setCategory(WonderlandCategories.translate(level.category(), language))
                        .setLength(1)
                        .setSource(2)
                        .setMode(1)
                        .setPublishTime(level.publishTime())
                        .setPublishState(2);
        if (level.tags() != null)
            for (var tag : level.tags())
                page.addTagList(WonderlandCategories.translate(tag, language));
        return page.build();
    }

    private static _WonderlandCover cover(WonderlandLevel level, String address) {
        if (WonderlandLevels.cover(level.guid()).isEmpty())
            return _WonderlandCover.getDefaultInstance();
        var url = address + "/cover/" + level.guid();
        return _WonderlandCover.newBuilder().setUrl(url).setUrlSmall(url).build();
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}
