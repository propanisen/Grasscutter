package emu.grasscutter.server.http.handlers;

import emu.grasscutter.server.http.Router;
import io.javalin.config.RoutesConfig;
import io.javalin.http.Context;

/**
 * The page the game opens for feedback. The game shows it in a small built-in browser without a
 * mouse pointer and without a way to sign in anywhere, so the page only needs to be read: it thanks
 * the player and names the address to open in a real browser.
 */
public final class FeedbackPageHandler implements Router {
    public static final String PATH = "/feedback";
    static final String PROJECT = "github.com/propanisen/Grasscutter";

    static final String PAGE =
            """
            <!DOCTYPE html>
            <html lang="en">
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>Grasscutter 7.2.0</title>
            <style>
              html, body { margin: 0; height: 100%; }
              body {
                display: flex; align-items: center; justify-content: center;
                background: #ece5d8; color: #3b4255;
                font-family: "Segoe UI", "Noto Sans", Arial, sans-serif;
              }
              main {
                max-width: 46rem; margin: 2rem; padding: 2.5rem 3rem;
                background: #f8f4ec; border: 2px solid #d3bc8e; border-radius: 1rem;
                text-align: center;
              }
              h1 { margin: 0 0 1rem; font-size: 2.2rem; color: #4a5366; }
              p { margin: 0.8rem 0; font-size: 1.35rem; line-height: 1.5; }
              .address {
                display: inline-block; margin: 1rem 0; padding: 0.7rem 1.4rem;
                background: #3b4255; color: #ffcb4d; border-radius: 0.6rem;
                font-size: 1.6rem; font-weight: 600; letter-spacing: 0.02em;
              }
              .small { font-size: 1.05rem; color: #6b7385; }
            </style>
            </head>
            <body>
            <main>
              <h1>Thank you for playing!</h1>
              <p>This server runs <b>Grasscutter 7.2.0</b>, which is free and open source.</p>
              <p>To report a problem or suggest something, open this address in a browser on your
                 computer or phone:</p>
              <div class="address">PROJECT/issues</div>
              <p class="small">Each server is run by its own owner. For problems with this server
                 itself, ask the person who runs it.</p>
            </main>
            </body>
            </html>
            """
                    .replace("PROJECT", PROJECT);

    @Override
    public void applyRoutes(RoutesConfig routes) {
        routes.get(PATH, FeedbackPageHandler::page);
    }

    private static void page(Context ctx) {
        ctx.contentType("text/html; charset=UTF-8");
        ctx.result(PAGE);
    }
}
