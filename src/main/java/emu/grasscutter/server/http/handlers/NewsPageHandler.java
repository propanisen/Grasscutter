package emu.grasscutter.server.http.handlers;

import emu.grasscutter.Grasscutter;
import emu.grasscutter.game.mail.ReleaseNews;
import emu.grasscutter.server.http.Router;
import emu.grasscutter.utils.Utils;
import io.javalin.config.RoutesConfig;
import io.javalin.http.Context;
import java.util.List;

/**
 * The page behind the announcements button: the notes of the last releases. The game opens it in
 * its own browser and gives up after twelve seconds unless the page reports that it has loaded.
 */
public final class NewsPageHandler implements Router {
    public static final String PATH = "/news";

    /** The address the game itself builds; AnnouncementsHandler serves it. */
    static final String GAME_PATH = "/hk4e/announcement/index.html";

    private static final String PAGE =
            """
            <!DOCTYPE html>
            <html lang="en">
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>Grasscutter</title>
            <style>
              body {
                margin: 0; background: #ece5d8; color: #3b4255;
                font-family: "Segoe UI", "Noto Sans", Arial, sans-serif;
              }
              main {
                max-width: 60rem; margin: 2rem auto 6rem; padding: 1.5rem 3rem 2.5rem;
                background: #f8f4ec; border: 2px solid #d3bc8e; border-radius: 1rem;
              }
              h1 { margin: 1rem 0; font-size: 2.1rem; color: #4a5366; }
              h2 { margin: 1.6rem 0 0.6rem; font-size: 1.5rem; color: #a8834a; }
              li, p { margin: 0.6rem 0; font-size: 1.2rem; line-height: 1.5; }
              li.sub { margin-left: 2rem; list-style: circle; }
              details { margin: 1rem 0; border-top: 2px solid #e2d6bd; }
              summary {
                padding: 0.9rem 0; font-size: 1.6rem; font-weight: bold; color: #4a5366;
                cursor: pointer;
              }
              summary small { margin-left: 0.6rem; font-weight: normal; color: #8a8577; }
              summary.picked { outline: 3px solid #d3bc8e; outline-offset: 2px; border-radius: 0.4rem; }
              #hint {
                display: none; position: fixed; bottom: 0; left: 0; right: 0; height: 4.2rem;
                align-items: center; justify-content: center; background: rgba(48, 55, 72, 0.95);
                border-top: 2px solid #d3bc8e; color: #f8f4ec; font-size: 1.2rem;
              }
              #hint span { display: inline-block; margin: 0 1.3rem; white-space: nowrap; }
              #hint b { display: inline-block; width: 2.3rem; height: 2.3rem; margin-right: 0.6rem;
                vertical-align: middle; }
              #hint svg { display: block; }
              #close {
                display: none; position: fixed; top: 1.5rem; right: 1.5rem; width: 3.5rem;
                height: 3.5rem; border: 2px solid #d3bc8e; border-radius: 50%; cursor: pointer;
                background: #f8f4ec; color: #4a5366; font-size: 1.8rem; line-height: 1;
              }
            </style>
            </head>
            <body>
            <main>
            CONTENT
            </main>
            <div id="hint">
              <div id="keys">
                <span><b id="choose"></b>Choose</span>
                <span><b id="confirm"></b><b id="fold"></b>Unfold / fold</span>
                <span><b id="back"></b>Close</span>
                <span><b id="menu"></b>Set buttons</span>
              </div>
              <div id="ask"></div>
            </div>
            <button id="close" type="button">&#x2715;</button>
            <script>
              // Only the game's own browser knows these addresses.
              if (/[?&]auth_appid=/.test(location.search)) {
                var tell = function (what) {
                  var frame = document.createElement("iframe");
                  frame.style.display = "none";
                  frame.src = "uniwebview://" + what;
                  document.body.appendChild(frame);
                };
                var leave = document.getElementById("close");
                var close = function () { tell("close"); };
                leave.style.display = "block";
                leave.onclick = close;
                document.addEventListener("keydown", function (event) {
                  if (event.key === "Escape") close();
                });
                window.addEventListener("load", function () { tell("remove_close"); });

                // Controller: the left stick scrolls, the D-pad picks a release and unfolds it (right)
                // or folds it (left). The game does not tell which buttons the player has set, so
                // Menu / Options asks for the two buttons and the page remembers them.
                // A button held while the page opened does not count.
                var heads = document.querySelectorAll("summary");
                var picked = 0;
                var pick = function (index) {
                  if (!heads.length) return;
                  heads[picked].className = "";
                  picked = Math.max(0, Math.min(heads.length - 1, index));
                  heads[picked].className = "picked";
                };
                var show = function () {
                  if (heads.length) window.scrollBy(0, heads[picked].getBoundingClientRect().top - 24);
                };
                // After scrolling, the visible release nearest to the middle is picked.
                var follow = function () {
                  var middle = window.innerHeight / 2, best = -1, distance = middle;
                  for (var i = 0; i < heads.length; i++) {
                    var away = Math.abs(heads[i].getBoundingClientRect().top - middle);
                    if (away < distance) { best = i; distance = away; }
                  }
                  if (best >= 0) pick(best);
                };
                // The buttons are drawn like the ones in the game: light discs with dark signs.
                var letters = { south: "A", east: "B", west: "X", north: "Y" };
                var signs = {
                  south: '<path d="M13 13 27 27M27 13 13 27"/>',
                  east: '<circle cx="20" cy="20" r="8"/>',
                  west: '<rect x="12.5" y="12.5" width="15" height="15"/>',
                  north: '<path d="M20 11 29 26H11Z"/>'
                };
                var draw = function (id, content) {
                  document.getElementById(id).innerHTML =
                    '<svg viewBox="0 0 40 40" fill="none" stroke="#3b4255" stroke-width="2.6"'
                    + ' stroke-linejoin="round" stroke-linecap="round">' + content + "</svg>";
                };
                var disc = '<circle cx="20" cy="20" r="18" fill="#f8f4ec" stroke="none"/>';
                var button = function (id, key) {
                  if (key === "menu") {
                    draw(id, '<rect x="9" y="3" width="22" height="34" rx="11" fill="#f8f4ec"'
                      + ' stroke="none"/><path d="M15 14H25M15 20H25M15 26H25"/>');
                  } else if (brand === "sony") {
                    draw(id, disc + signs[key]);
                  } else {
                    draw(id, disc + '<text x="20" y="27.5" text-anchor="middle" font-size="21"'
                      + ' font-weight="bold" fill="#3b4255" stroke="none">' + letters[key] + "</text>");
                  }
                };
                var cross = function (id, arrows) {
                  draw(id, '<path d="M14 3H26V14H37V26H26V37H14V26H3V14H14Z" fill="#7d8496"'
                    + ' stroke="#7d8496"/><path fill="#f8f4ec" stroke="#f8f4ec" d="' + arrows + '"/>');
                };
                var faces = ["south", "east", "west", "north"];
                var brand = "", confirm = "south", back = "east";
                // While the player sets the buttons: "confirm", then "back".
                var asking = "";
                try {
                  var saved = (localStorage.getItem("buttons") || "").split(",");
                  if (faces.indexOf(saved[0]) >= 0 && faces.indexOf(saved[1]) >= 0) {
                    confirm = saved[0];
                    back = saved[1];
                  }
                } catch (e) { }
                var legend = function () {
                  button("confirm", confirm);
                  button("back", back);
                  button("menu", "menu");
                  cross("choose", "M14 3H26V12L20 18 14 12ZM14 37H26V28L20 22 14 28Z");
                  cross("fold", "M3 14V26H12L18 20 12 14ZM37 14V26H28L22 20 28 14Z");
                  document.getElementById("keys").style.display = asking ? "none" : "block";
                  document.getElementById("ask").textContent = !asking ? ""
                    : asking === "confirm" ? "Press your button for: Unfold / fold"
                    : "Press your button for: Close";
                  document.getElementById("hint").style.display = "flex";
                };
                var set = function (face) {
                  if (asking === "confirm") {
                    confirm = face;
                    asking = "back";
                  } else if (face !== confirm) {
                    back = face;
                    asking = "";
                    try { localStorage.setItem("buttons", confirm + "," + back); } catch (e) { }
                  }
                  legend();
                };
                var brandOf = function (id) {
                  if (/xbox|xinput|045e/i.test(id)) return "xbox";
                  return /sony|054c|playstation|dualsense|dualshock|wireless controller/i.test(id)
                    ? "sony" : "xbox";
                };
                var fold = function (open) {
                  if (!heads.length) return;
                  pick(picked);
                  heads[picked].parentNode.open = open;
                  show();
                };
                var before = null;
                // The browser reports a controller only after its first input, so the bar starts
                // with the one from the last time and goes away when the mouse is used.
                try { brand = localStorage.getItem("controller") || ""; } catch (e) { }
                if (brand === "xbox" || brand === "sony") legend();
                else brand = "";
                document.addEventListener("mousemove", function (event) {
                  if (!event.movementX && !event.movementY) return;
                  document.getElementById("hint").style.display = "none";
                  brand = "";
                });
                var step = function () {
                  var pads = navigator.getGamepads ? navigator.getGamepads() : [];
                  var now = {}, move = 0, found = "";
                  // One controller can be listed twice, so the pads are read together.
                  for (var i = 0; i < pads.length; i++) {
                    var pad = pads[i];
                    if (!pad) continue;
                    if (!found) found = brand || brandOf(pad.id);
                    var standard = pad.mapping === "standard";
                    var read = function (name, n) {
                      if (!pad.buttons[n] || !pad.buttons[n].pressed) return;
                      now[name] = true;
                      found = brandOf(pad.id);
                    };
                    read("south", standard ? 0 : 1);
                    read("east", standard ? 1 : 2);
                    read("west", standard ? 2 : 0);
                    read("north", 3);
                    read("menu", 9);
                    read("up", 12);
                    read("down", 13);
                    read("left", 14);
                    read("right", 15);
                    // Without a known layout the D-pad is one axis, clockwise from up (-1) to 1.
                    var hat = standard || pad.axes.length < 10 ? 2 : pad.axes[9];
                    if (hat >= -1 && hat <= 1.01) {
                      now[["up", "right", "down", "left"][Math.round((hat + 1) * 1.75) % 4]] = true;
                    }
                    if (Math.abs(pad.axes[1] || 0) > 0.25) move = pad.axes[1];
                  }
                  if (found) {
                    if (found !== brand && (move || Object.keys(now).length)) {
                      brand = found;
                      try { localStorage.setItem("controller", brand); } catch (e) { }
                      legend();
                    }
                    var pressed = function (name) { return before && now[name] && !before[name]; };
                    if (asking) {
                      var face = faces.filter(pressed)[0];
                      if (face) set(face);
                      now.used = true;
                    } else if (pressed("menu")) {
                      asking = "confirm";
                      legend();
                    } else if (pressed(back)) {
                      close();
                      return;
                    }
                    if (move) { window.scrollBy(0, move * 18); follow(); }
                    if (pressed("up")) { pick(picked - 1); show(); }
                    if (pressed("down")) { pick(picked + 1); show(); }
                    if (pressed("right")) fold(true);
                    if (pressed("left")) fold(false);
                    if (!now.used && pressed(confirm) && heads.length) {
                      fold(!heads[picked].parentNode.open);
                    }
                    before = now;
                  }
                  requestAnimationFrame(step);
                };
                requestAnimationFrame(step);
              }
            </script>
            </body>
            </html>
            """;

    @Override
    public void applyRoutes(RoutesConfig routes) {
        routes.get(PATH, NewsPageHandler::page);
    }

    static void page(Context ctx) {
        Grasscutter.getLogger().debug("News page opened by {}", Utils.address(ctx));
        ctx.contentType("text/html; charset=UTF-8");
        ctx.result(render(ReleaseNews.releases()));
    }

    /** The newest release stands open, the older ones unfold with a click. */
    static String render(List<ReleaseNews.Release> releases) {
        var html = new StringBuilder("<h1>What's new in Grasscutter</h1>");
        if (releases.isEmpty()) html.append("<p>There is no news yet.</p>");
        boolean newest = true;
        for (var release : releases) {
            html.append(newest ? "<details open>" : "<details>")
                    .append("<summary>")
                    .append(escape(release.tag()));
            if (!release.date().isEmpty()) {
                html.append(" <small>").append(escape(release.date())).append("</small>");
            }
            html.append("</summary>").append(notes(release.notes())).append("</details>");
            newest = false;
        }
        return PAGE.replace("CONTENT", html);
    }

    /** Turns a changelog section into HTML; the callout for server owners is left out. */
    private static String notes(String notes) {
        var html = new StringBuilder();
        // The element that is still open: "li", "p" or nothing.
        String open = "";
        boolean list = false;
        for (var raw : notes.split("\\R")) {
            var line = raw.strip();
            boolean heading = raw.startsWith("### ");
            boolean item = line.startsWith("- ");
            boolean nested = item && !raw.startsWith("- ");
            if (line.startsWith(">")) continue;
            if (!heading && !item && !line.isEmpty() && !open.isEmpty()) {
                html.append(' ').append(text(line));
                continue;
            }
            if (!open.isEmpty()) html.append("</").append(open).append('>');
            open = "";
            if (list && !item && !line.isEmpty()) {
                html.append("</ul>");
                list = false;
            }
            if (line.isEmpty()) continue;
            if (heading) {
                html.append("<h2>").append(text(line.substring(4))).append("</h2>");
            } else if (item) {
                if (!list) html.append("<ul>");
                list = true;
                open = "li";
                html.append(nested ? "<li class=\"sub\">" : "<li>").append(text(line.substring(2)));
            } else {
                open = "p";
                html.append("<p>").append(text(line));
            }
        }
        if (!open.isEmpty()) html.append("</").append(open).append('>');
        if (list) html.append("</ul>");
        return html.toString();
    }

    private static String text(String markdown) {
        return escape(ReleaseNews.plain(markdown));
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
