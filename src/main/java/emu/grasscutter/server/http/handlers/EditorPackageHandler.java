package emu.grasscutter.server.http.handlers;

import emu.grasscutter.game.beyond.EditorPackage;
import emu.grasscutter.server.http.Router;
import io.javalin.config.RoutesConfig;
import io.javalin.http.Context;
import java.io.IOException;
import java.nio.file.Files;

/** Hands the package of the level editor to the launcher of the players. */
public final class EditorPackageHandler implements Router {
    @Override
    public void applyRoutes(RoutesConfig routes) {
        routes.get("/editor/package.json", EditorPackageHandler::describe);
        routes.get("/editor/package.zip", EditorPackageHandler::send);
    }

    private static void describe(Context ctx) {
        var info = EditorPackage.INSTANCE.describe();
        if (info.isPresent()) ctx.contentType("application/json").result(info.get());
        else ctx.status(404);
    }

    private static void send(Context ctx) throws IOException {
        var file = EditorPackage.INSTANCE.file();
        if (file.isEmpty()) {
            ctx.status(404);
            return;
        }
        ctx.writeSeekableStream(
                Files.newInputStream(file.get()), "application/zip", Files.size(file.get()));
    }
}
