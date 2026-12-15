package emu.grasscutter.server.http.objects;

import static emu.grasscutter.config.Configuration.DISPATCH_INFO;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.utils.FileUtils;
import io.javalin.http.*;
import java.io.*;

public class WebStaticVersionResponse implements Handler {

    private static void getPageResources(String path, Context ctx) {
        try (InputStream filestream = FileUtils.readResourceAsStream(path)) {
            ContentType fromExtension =
                    ContentType.contentTypeByExtension(path.substring(path.lastIndexOf(".") + 1));
            ctx.contentType(
                    fromExtension != null ? fromExtension : ContentType.APPLICATION_OCTET_STREAM);
            ctx.result(filestream.readAllBytes());
        } catch (Exception e) {
            if (DISPATCH_INFO.logRequests == Grasscutter.ServerDebugMode.MISSING) {
                Grasscutter.getLogger().warn("Webstatic File Missing: " + path);
            }
            ctx.status(404);
        }
    }

    @Override
    public void handle(Context ctx) throws IOException {
        // The bundle is named <id>-<language>.json, e.g. m2020030410-zh-cn.json. Cutting at the
        // last '-' turned zh-cn into "cn.json", which does not exist, so every Chinese client got
        // no strings and its login screen showed the raw keys.
        String file = ctx.path().substring(ctx.path().lastIndexOf("/") + 1);
        String requestFor = file.substring(file.indexOf("-") + 1);

        getPageResources("/webstatic/" + bundledFile(requestFor), ctx);
    }

    /**
     * The newer SDK of the Android client asks for region-qualified names such as de-de.json or
     * ja-jp.json. Only zh-cn and zh-tw are bundled with a region; the others fall back to the
     * language alone, otherwise the login window shows its raw keys.
     */
    static String bundledFile(String requestFor) {
        if (Grasscutter.class.getResource("/webstatic/" + requestFor) != null) return requestFor;
        int dash = requestFor.indexOf('-');
        if (dash < 0 || requestFor.startsWith("zh-")) return requestFor;
        return requestFor.substring(0, dash) + ".json";
    }
}
