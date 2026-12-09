package emu.grasscutter.server.http.handlers;

/** The HTML of {@link AccountPageHandler}: sign up and change the password, English and German. */
final class AccountPage {
    private AccountPage() {}

    static final String HTML =
            """
            <!DOCTYPE html>
            <html lang="en">
            <head>
            <meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1">
            <title>Grasscutter 7.2.0 - Account</title>
            <style>
              * { box-sizing: border-box; }
              body {
                margin: 0; background: #ece5d8; color: #3b4255;
                font-family: "Segoe UI", "Noto Sans", Arial, sans-serif;
              }
              /* Room below the form, so a field can scroll up above the on-screen keyboard. */
              main { max-width: 34rem; margin: 0 auto; padding: 1rem 1rem 70vh; }
              .tabs { display: flex; gap: 0.5rem; margin-bottom: 0.8rem; }
              .tabs button {
                flex: 1; margin: 0; padding: 0.55rem; font-size: 1rem; font-weight: 600;
                color: #6b7385; background: #f8f4ec; border: 2px solid #d3bc8e;
                border-radius: 2rem;
              }
              .tabs button.on { color: #3b4255; background: #d3bc8e; }
              section {
                padding: 0.9rem 1.2rem; background: #f8f4ec; border: 2px solid #d3bc8e;
                border-radius: 1rem;
              }
              section[hidden] { display: none; }
              p.note { margin: 0 0 0.6rem; font-size: 0.9rem; color: #6b7385; }
              .row { display: flex; align-items: center; gap: 0.8rem; margin: 0.45rem 0; }
              label { flex: 0 0 38%; font-size: 0.95rem; }
              input {
                flex: 1; min-width: 0; padding: 0.5rem 0.7rem; font-size: 1rem; color: #3b4255;
                background: #fff; border: 1.5px solid #d3bc8e; border-radius: 0.5rem;
              }
              .send {
                width: 100%; margin-top: 0.7rem; padding: 0.65rem; font-size: 1.05rem;
                font-weight: 600; color: #3b4255; border: 0; border-radius: 2rem;
                background: linear-gradient(#ffd780, #f2b134); cursor: pointer;
              }
              .send:disabled { opacity: 0.6; }
              .msg { min-height: 1.3rem; margin-top: 0.5rem; font-size: 0.95rem; }
              .ok { color: #4e7a3a; } .err { color: #b5523b; }
            </style>
            </head>
            <body>
            <main>
              <div class="tabs">
                <button type="button" data-tab="register" data-t="regTitle">Create account</button>
                <button type="button" data-tab="password" data-t="pwTitle">Change password</button>
              </div>
              <section id="tab-register">
                <p class="note" data-t="regNote">Then sign in with this name and password in the
                  game.</p>
                <form id="register" action="/account/register">
                  <div class="row"><label for="r-name" data-t="name">Account name</label>
                    <input id="r-name" name="username" autocomplete="username" required></div>
                  <div class="row"><label for="r-pass" data-t="password">Password</label>
                    <input id="r-pass" name="password" type="password"
                           autocomplete="new-password" required></div>
                  <div class="row"><label for="r-rep" data-t="repeat">Repeat password</label>
                    <input id="r-rep" name="repeat" type="password"
                           autocomplete="new-password" required></div>
                  <button class="send" data-t="regButton">Create account</button>
                  <div class="msg" role="status"></div>
                </form>
              </section>
              <section id="tab-password" hidden>
                <p class="note" data-t="pwNote">Forgot your password? Ask the person who runs
                  this server to reset it.</p>
                <form id="password" action="/account/password">
                  <div class="row"><label for="p-name" data-t="name">Account name</label>
                    <input id="p-name" name="username" autocomplete="username" required></div>
                  <div class="row"><label for="p-old" data-t="old">Current password</label>
                    <input id="p-old" name="old" type="password"
                           autocomplete="current-password"></div>
                  <div class="row"><label for="p-pass" data-t="newPassword">New password</label>
                    <input id="p-pass" name="password" type="password"
                           autocomplete="new-password" required></div>
                  <div class="row"><label for="p-rep" data-t="repeat">Repeat password</label>
                    <input id="p-rep" name="repeat" type="password"
                           autocomplete="new-password" required></div>
                  <button class="send" data-t="pwButton">Change password</button>
                  <div class="msg" role="status"></div>
                </form>
              </section>
            </main>
            <script>
            const T = {
              en: {
                regTitle: "Create account",
                regNote: "Then sign in with this name and password in the game.",
                name: "Account name", password: "Password", repeat: "Repeat password",
                regButton: "Create account", pwTitle: "Change password",
                pwNote: "Forgot your password? Ask the person who runs this server to reset it.",
                old: "Current password", newPassword: "New password",
                pwButton: "Change password",
                OK_register: "Account created. You can sign in in the game now.",
                OK_password: "Password changed.",
                DISABLED: "This server does not allow creating accounts here.",
                BAD_NAME: "Names must not be empty, longer than 32 characters or contain '@' or '.'.",
                NAME_TAKEN: "This name is already taken.",
                SHORT_PASSWORD: "The password needs at least 6 characters.",
                LONG_PASSWORD: "The password may have at most 64 characters.",
                MISMATCH: "The two passwords are not the same.",
                TOO_MANY: "Too many new accounts from this address. Try again in an hour.",
                UNKNOWN_ACCOUNT: "There is no account with this name.",
                WRONG_PASSWORD: "The current password is wrong.",
                FAILED: "That did not work. Try again later.",
                NETWORK: "The server cannot be reached."
              },
              de: {
                regTitle: "Konto erstellen",
                regNote: "Danach im Spiel mit diesem Namen und Passwort anmelden.",
                name: "Kontoname", password: "Passwort", repeat: "Passwort wiederholen",
                regButton: "Konto erstellen", pwTitle: "Passwort ändern",
                pwNote: "Passwort vergessen? Frag die Person, die diesen Server betreibt.",
                old: "Aktuelles Passwort", newPassword: "Neues Passwort",
                pwButton: "Passwort ändern",
                OK_register: "Konto erstellt. Du kannst dich jetzt im Spiel anmelden.",
                OK_password: "Passwort geändert.",
                DISABLED: "Auf diesem Server kann man hier keine Konten erstellen.",
                BAD_NAME: "Namen dürfen nicht leer oder länger als 32 Zeichen sein und kein '@' oder '.' enthalten.",
                NAME_TAKEN: "Dieser Name ist schon vergeben.",
                SHORT_PASSWORD: "Das Passwort braucht mindestens 6 Zeichen.",
                LONG_PASSWORD: "Das Passwort darf höchstens 64 Zeichen haben.",
                MISMATCH: "Die beiden Passwörter sind nicht gleich.",
                TOO_MANY: "Zu viele neue Konten von dieser Adresse. Versuch es in einer Stunde wieder.",
                UNKNOWN_ACCOUNT: "Es gibt kein Konto mit diesem Namen.",
                WRONG_PASSWORD: "Das aktuelle Passwort ist falsch.",
                FAILED: "Das hat nicht geklappt. Versuch es später noch einmal.",
                NETWORK: "Der Server ist nicht erreichbar."
              }
            };
            const lang = (navigator.language || "en").toLowerCase().startsWith("de") ? "de" : "en";
            const t = T[lang];
            document.documentElement.lang = lang;
            document.querySelectorAll("[data-t]").forEach(e => { e.textContent = t[e.dataset.t]; });
            function show(tab) {
              for (const b of document.querySelectorAll(".tabs button")) {
                b.classList.toggle("on", b.dataset.tab === tab);
                document.getElementById("tab-" + b.dataset.tab).hidden = b.dataset.tab !== tab;
              }
            }
            document.querySelectorAll(".tabs button")
                .forEach(b => b.addEventListener("click", () => show(b.dataset.tab)));
            // The Android login window opens this page with #/...forgot... or #/...register...
            show(/forgot|password/i.test(location.hash) ? "password" : "register");
            // On a phone the keyboard covers the lower half: move the field to the top.
            document.querySelectorAll("input").forEach(i => i.addEventListener("focus", () =>
              setTimeout(() => i.scrollIntoView({ block: "start", behavior: "smooth" }), 300)));
            for (const form of document.querySelectorAll("form")) {
              form.addEventListener("submit", async ev => {
                ev.preventDefault();
                const msg = form.querySelector(".msg");
                const button = form.querySelector(".send");
                button.disabled = true;
                let text, ok = false;
                try {
                  const res = await fetch(form.getAttribute("action"), {
                    method: "POST", body: new URLSearchParams(new FormData(form))
                  });
                  const result = (await res.json()).result;
                  ok = result === "OK";
                  text = ok ? t["OK_" + form.id] : (t[result] || t.FAILED);
                  if (ok) form.querySelectorAll("input[type=password]").forEach(i => i.value = "");
                } catch (e) {
                  text = t.NETWORK;
                }
                msg.textContent = text;
                msg.className = "msg " + (ok ? "ok" : "err");
                button.disabled = false;
                // Close the on-screen keyboard so the answer is visible.
                if (document.activeElement) document.activeElement.blur();
                msg.scrollIntoView({ block: "center", behavior: "smooth" });
              });
            }
            </script>
            </body>
            </html>
            """;
}
