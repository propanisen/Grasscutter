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
                margin: 0; min-height: 100vh; display: flex; align-items: center;
                justify-content: center; background: #ece5d8; color: #3b4255;
                font-family: "Segoe UI", "Noto Sans", Arial, sans-serif;
              }
              .wrap { display: flex; flex-wrap: wrap; gap: 1.5rem; justify-content: center;
                      margin: 1.5rem; }
              section {
                width: 22rem; max-width: 100%; padding: 1.6rem 1.8rem;
                background: #f8f4ec; border: 2px solid #d3bc8e; border-radius: 1rem;
              }
              h1 { margin: 0 0 0.3rem; font-size: 1.6rem; color: #4a5366; }
              p.note { margin: 0 0 1rem; font-size: 0.95rem; color: #6b7385; }
              label { display: block; margin: 0.7rem 0 0.25rem; font-size: 0.95rem; }
              input {
                width: 100%; padding: 0.6rem 0.8rem; font-size: 1rem; color: #3b4255;
                background: #fff; border: 1.5px solid #d3bc8e; border-radius: 0.5rem;
              }
              button {
                width: 100%; margin-top: 1.2rem; padding: 0.75rem; font-size: 1.05rem;
                font-weight: 600; color: #3b4255; border: 0; border-radius: 2rem;
                background: linear-gradient(#ffd780, #f2b134); cursor: pointer;
              }
              button:disabled { opacity: 0.6; }
              .msg { min-height: 1.4rem; margin-top: 0.8rem; font-size: 0.95rem; }
              .ok { color: #4e7a3a; } .err { color: #b5523b; }
            </style>
            </head>
            <body>
            <div class="wrap">
              <section>
                <h1 data-t="regTitle">Create account</h1>
                <p class="note" data-t="regNote">Then sign in with this name and password in the
                  game.</p>
                <form id="register" action="/account/register">
                  <label for="r-name" data-t="name">Account name</label>
                  <input id="r-name" name="username" autocomplete="username" required>
                  <label for="r-pass" data-t="password">Password</label>
                  <input id="r-pass" name="password" type="password"
                         autocomplete="new-password" required>
                  <label for="r-rep" data-t="repeat">Repeat password</label>
                  <input id="r-rep" name="repeat" type="password"
                         autocomplete="new-password" required>
                  <button data-t="regButton">Create account</button>
                  <div class="msg" role="status"></div>
                </form>
              </section>
              <section>
                <h1 data-t="pwTitle">Change password</h1>
                <p class="note" data-t="pwNote">Forgot your password? Ask the person who runs
                  this server to reset it.</p>
                <form id="password" action="/account/password">
                  <label for="p-name" data-t="name">Account name</label>
                  <input id="p-name" name="username" autocomplete="username" required>
                  <label for="p-old" data-t="old">Current password</label>
                  <input id="p-old" name="old" type="password" autocomplete="current-password">
                  <label for="p-pass" data-t="newPassword">New password</label>
                  <input id="p-pass" name="password" type="password"
                         autocomplete="new-password" required>
                  <label for="p-rep" data-t="repeat">Repeat password</label>
                  <input id="p-rep" name="repeat" type="password"
                         autocomplete="new-password" required>
                  <button data-t="pwButton">Change password</button>
                  <div class="msg" role="status"></div>
                </form>
              </section>
            </div>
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
            // The Android login window opens this page with #/...forgot... or #/...register...
            if (/forgot|password/i.test(location.hash)) {
              const pw = document.getElementById("password").closest("section");
              pw.parentNode.prepend(pw);
            }
            for (const form of document.querySelectorAll("form")) {
              form.addEventListener("submit", async ev => {
                ev.preventDefault();
                const msg = form.querySelector(".msg");
                const button = form.querySelector("button");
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
              });
            }
            </script>
            </body>
            </html>
            """;
}
