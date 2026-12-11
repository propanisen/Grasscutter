# Grasscutter 7.2.0

A private server for Genshin Impact **7.2.0**, made for playing the story.

> This is a research and preservation project. It is not affiliated with, endorsed by, or
> connected to HoYoverse / miHoYo in any way, and it is not for commercial use. Never use the
> credentials of an official account with a private server.

The focus is **the story**: quests, cutscenes and the world should work from the prologue on, and
progress is kept across sessions. Bugs found while playing are fixed here, with a test for each
fix where possible.

> [!WARNING]
> 7.2 support is still in progress and many things are missing or broken. See what works below.

## What works

| | Part | Notes |
| --- | --- | --- |
| ✅ | Login, mail, Paimon menu, reviving | |
| ✅ | Exploring: waypoints, chests, viewpoints, gliding challenges | |
| ✅ | Adventure Rank, World Level, reward multiplier | Lowering the World Level in the menu does not work. |
| ✅ | Wishes, shops | Genesis Crystals for outfits come by welcome mail. |
| 🟡 | Story | Server-side up to Sumeru Act V; played in the game up to “Behind the Scenes” in Mondstadt. [More](docs/story.md) |
| 🟡 | Achievements | Quests, regions, waypoints and chests are granted; many other kinds are not checked yet. |
| 🟡 | Miliastra Wonderland | Lobby, costumes and items work; levels, tasks and rewards do not. |
| ❌ | Battle Pass | The reward track stays empty and the window does not react. Hidden by default. |
| ❌ | Announcements board | Does not load; release notes come by mail. |
| ❌ | Story after Sumeru Act V | Server-side: *Caribert* gets through; *Inversion of Genesis* and Fontaine Act I get further but stop partway. In the game, *Caribert* stopped at a missing scene script; such steps are now skipped (1083 Archon Quest steps), not tested in the game yet. [More](docs/story.md#missing-scene-scripts) |
| ✅ | Android 7.2 | Login, the whole game download from the server and playing work. [More](docs/status.md#android) |
| ❔ | Domains | Domains without server scene scripts (newer story and event domains, 12 Artifact, Talent and Weapon domains) cannot be entered; the scripts are missing from all resource packs. The others are not tested in the game yet. [More](docs/story.md#missing-scene-scripts) |
| ❔ | Ley Lines, Serenitea Pot, Spiral Abyss, co-op | Not tested in the game yet. |

✅ works, played in the game · 🟡 in part · ❌ does not work · ❔ not tested yet.
Every part in detail: [docs/status.md](docs/status.md).

## Different from the official game

On purpose, and mostly adjustable in `config.json`:

- **Rewards** can be multiplied, e.g. 8× Mora, Primogems, experience (Adventure EXP and EXP
  materials) and materials.
- **Welcome mails** with 1,000,000 Primogems, 10,000,000 Mora and 100,000 Genesis Crystals.
- **One permanent wish banner** on which every 5-star can be chosen, paid with Intertwined Fates
  (bought with Primogems). Or,
  switched on in `config.json`, the event banners of every version, a new one each week.
- **`/gm` for players**: `/gm help` lists what you can do, `/gm oculus collect <region|all>`
  collects all oculi of a region.
- **Release notes** come by mail; feedback and community buttons lead to this project.

All of it, with the settings: [docs/differences.md](docs/differences.md).

## Playing on Linux: GCLauncher

[**GCLauncher**](https://github.com/propanisen/GCLauncher) is the launcher that goes with this
server. It keeps a list of your servers and shows whether they are online, downloads and applies
the client patch, and starts the game through Proton, with one **Launch** button.

On Windows, use the client patch
[hk4e-patch-universal](https://github.com/propanisen/hk4e-patch-universal) directly.

## Playing on Android

[**Grasscutter-Android**](https://github.com/propanisen/Grasscutter-Android) is a guide and build
script for an Android 7.2 app that asks for the server's address at every start and sends all
game traffic there. The game's 78 GB download can come from the server too, see
[Android download mirror](docs/setup.md#android-download-mirror).

## Accounts without the server console

Players create their account themselves:

- **Android:** tap **Register now** in the game's login window. It opens the server's account
  page inside the game. **Forgot password** opens the same page, where the password can be
  changed.
- **PC with [GCLauncher](https://github.com/propanisen/GCLauncher) 0.5.1 or newer:** click
  **Register now** or **Forgot password** in the login window. The launcher routes the game's
  built-in browser to the server, so both open the server's account page and nothing goes to
  HoYoverse. This is on by default.
- **PC with another launcher:** open `http://<server>:8088/account` in a browser. **Register
  now** and **Forgot password** in the login window open HoYoverse's own pages there, which do
  nothing for this server.

The page has two tabs, *Create account* and *Change password*. It is in 15 languages (English,
German, French, Spanish, Portuguese, Italian, Russian, Turkish, Japanese, Korean, Simplified and
Traditional Chinese, Thai, Vietnamese, Indonesian) and follows the device language; `?lang=fr`
in the address picks one. Other languages fall back to English.
A forgotten password can only be reset by the server owner. `account.webRegistration` in
`config.json` turns the page off.

## Quick start

You need Java 21, MongoDB, the 7.2.0 resource pack and a patched 7.2.0 game client.

1. Download `grasscutter-7.2.0-<n>.zip` from the
   [latest release](https://github.com/propanisen/Grasscutter/releases/latest) and unpack it.
2. Put the resource pack into `resources/`:
   `git clone --depth 1 https://github.com/propanisen/Grasscutter-Resource.git resources`
3. Start the server once with `./start.sh` (Windows: `ServerStart.cmd`). It writes `config.json`.
4. Set `server.http.accessAddress` and `server.game.accessAddress` in `config.json` to the
   server's LAN IP, start it again, and open TCP `8088` and UDP `22101`.
5. Create an account at `http://<server>:8088/account` in a browser, or with `account create <name>`
   in the server console. Log in with that name and password. The first login on a new server
   takes longer (the server prepares the world once and caches it in `cache/`); later ones are
   quicker.

The full guide, all settings (reward multiplier, Battle Pass, hiding menu icons), running it as a
service and updating are in [docs/setup.md](docs/setup.md).

## Documentation

- [docs/status.md](docs/status.md): what works and what does not, in detail.
- [docs/story.md](docs/story.md): story progress, the automatic story walk, known data gaps.
- [docs/differences.md](docs/differences.md): what is different from the official game on purpose.
- [docs/setup.md](docs/setup.md): installation, settings, commands.
- [docs/dev/](docs/dev/README.md): technical notes for developers.
- [CHANGELOG.md](CHANGELOG.md): what changed in each release.

## Building from source

Both `java -version` and `javac -version` must report 21.

```sh
git clone https://github.com/propanisen/Grasscutter.git
cd Grasscutter
./gradlew jar -PskipHandbook=1
```

`grasscutter-7.2.0.jar` is written to the project root. Without `-PskipHandbook=1` the build also
creates the in-game handbook, which needs Node.js.

Run the tests that need neither MongoDB nor the resource pack:

```sh
./gradlew test -PskipHandbook=1 -PexcludeTags=integration
```

A plain `./gradlew test` also runs the integration tests; they need MongoDB and `resources/`.

When a build fails, keep the console output from `FAILURE: Build failed with an exception` on,
including the first `error:` or `Caused by:` line. Add `--stacktrace` for details.

## Releases

What changed in each release is in [CHANGELOG.md](CHANGELOG.md) and in the
[release notes](https://github.com/propanisen/Grasscutter/releases).

Every push and pull request is built and tested by GitHub Actions. Pushing a tag such as
`v7.2.0-2` publishes a release with the zip, the jar and `SHA256SUMS`; its notes are the matching
section of the changelog. The number after the dash counts releases for the same game version.

## Licence

Released under the **GNU General Public License v3.0**. See [`LICENSE`](LICENSE).

`LICENSE-ClassGraph.txt` is not this project's licence. ClassGraph is an MIT-licensed dependency
whose compiled classes ship inside `grasscutter-7.2.0.jar`, and MIT asks only that its notice
remain with the distribution.

## Credits

This server continues [**AstaPS**](https://github.com/MeChen618/AstaPS) by MeChen618 and its
contributors, which this repository was forked from, and uses the resource pack from
[AstaPS-Resource](https://github.com/MeChen618/AstaPS-Resource). AstaPS is based on
[**Grasscutter**](https://github.com/Grasscutters/Grasscutter); reference projects were
**LunaGC** and **HunkyMeow**. Protocol definitions are sourced from **Shizuki♡**.

The client patch, [hk4e-patch-universal](https://github.com/propanisen/hk4e-patch-universal),
continues work by [capyb2222](https://github.com/capyb2222/animegamepatch),
[KitsukiDev](https://github.com/KitsukiDev/hk4e-patch-universal),
[oureveryday](https://github.com/oureveryday/) and the original hk4e-patch by
[xeondev](https://git.xeondev.com/reversedrooms/hk4e-patch).

The import commit at the root of this repository credits by name the authors whose work it carries.

