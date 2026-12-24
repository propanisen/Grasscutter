# Grasscutter 7.3.0

A private server for the anime game with the emergency food (**7.3.0**), made for playing the story.

The focus is **the story**: quests, cutscenes and the world should work from the prologue on, and
progress is kept across sessions. Bugs found while playing are fixed here, with a test for each
fix where possible.

> [!WARNING]
> 7.3 support is still in progress and many things are missing or broken. See what works below.

## Game versions

This server follows game version **7.3.0** for now. It does not move to each new game version
right after its release: porting a version is a lot of work, so only every second or third
version is followed and the ones between are skipped. 7.4.0, for example, will not come straight
after its release. The time goes into the story and into making the game's features work, so
please be patient.

Found a problem? Please [open an issue](https://github.com/propanisen/Grasscutter/issues). Want
to help? Pull requests and help with testing are very welcome. Thank you!

> [!IMPORTANT]
> **Back up your game client.** The official launcher updates the game to the newest version,
> and a newer client cannot connect to this server. Keep a copy of your 7.3.0 game folder, and if
> you play on Android, a copy of the 7.3.0 app (APK) and its game data too.
>
> No 7.3.0 client yet? [tools/windows-client-7.3.0.py](tools/windows-client-7.3.0.py) downloads it
> from the official server, as long as that still hands out 7.3.0
> ([details](docs/setup.md#requirements)).

## What works

| | Part | In short |
| --- | --- | --- |
| ✅ | Login, mail, Paimon menu, reviving | |
| ✅ | Exploring: waypoints, chests, viewpoints, gliding challenges | |
| ✅ | Wishes, shops | |
| ✅ | Adventure Rank, World Level, reward multiplier | |
| ✅ | Android 7.3 | Played with the 7.3.0 app, including the game download from the server. |
| 🟡 | Story | Story walk (server-side) complete from Mondstadt to Snezhnaya, every chapter up to Snezhnaya Act VIII, with skipped steps from Fontaine on; in the game up to *The Fond Farewell* (end of Liyue Act III). [Story](docs/story.md) |
| 🟡 | Achievements | Only some kinds are granted. |
| 🟡 | Domains | Many newer ones are not playable, among them 124 of the 300 Artifact, Talent and Weapon levels. Dvalin works. |
| 🟡 | Miliastra Wonderland | Figure, hall and merchant work; the Look-Kombi screen and levels do not yet. [Details](docs/status.md#activities) |
| 🟡 | Spiral Abyss | Floor 1, chamber 1 played; the rest not yet tested. |
| 🟡 | Battle Pass | Rewards and the daily login mission work; many missions do not count yet. |
| ❌ | Announcements board | |
| 🟡 | Character Story Quests | They open from the quest menu with a Story Key. Few are played to the end so far. |
| 🟡 | Hangout Events | Built in; only the start of one is tested. |
| 🟡 | Tribal Chronicles | Built in; one act is played to its end so far. |
| ✅ | Serenitea Pot | Building, companions, crafting, Realm Currency, the depot and the Trust Rank work. Gardening is missing. |
| ✅ | Ley Line Outcrops | |
| ✅ | Co-op | Walking together, two-player puzzles, domains through matchmaking and inviting friends into a domain team work. |

✅ works, played in the game · 🟡 in part · ❌ does not work · ❔ not tested yet.
Why, since when and what exactly: [docs/status.md](docs/status.md).

The table comes from playing with 7.2.0. With 7.3.0 so far tested in the game, on PC and on Android: login, mail,
reviving, achievements, the map, cooking, forging, crafting, weapon and character level-ups, the
friend list and domains. The story walk (server-side) finishes 711 main quests, now including
Snezhnaya Acts V to VIII from 7.2 and 7.3 (not yet tested in the game). The rest is still to be
checked with 7.3.0.

## Different from the official game

On purpose, and mostly adjustable in `config.json`:

- **Rewards** can be multiplied, e.g. 8× Mora, Primogems, experience (Adventure EXP and EXP
  materials) and materials.
- **Welcome mails** with 1,000,000 Primogems, 10,000,000 Mora and 100,000 Genesis Crystals.
- **One permanent wish banner** on which every 5-star can be chosen, paid with Intertwined Fates
  (bought with Primogems, also right in the wish screen). Or, switched on in `config.json`, the
  event character banners of every version, a new one each week, with the choose-any banner as an
  extra tab.
- **`/gm` for players**: `/gm help` lists what you can do, `/gm oculus collect <region|all>`
  collects all oculi of a region.
- **Release notes** come by mail; feedback and community buttons lead to this project.

All of it, with the settings: [docs/differences.md](docs/differences.md).

## Playing on PC: GCLauncher

[**GCLauncher**](https://github.com/propanisen/GCLauncher) is the launcher that goes with this
server, for Linux (AppImage) and Windows (exe). It keeps a list of your servers and shows whether
they are online, downloads and applies the client patch, and starts the game with one **Launch**
button: through Proton on Linux, directly on Windows.

On Windows there are two ways:

- **GCLauncher** (installer `GCLauncher-Setup-x64.exe` or the portable exe, new in 0.8.0, tested on a real
  Windows PC with a server on another machine). If the game is in a folder like `C:\Program Files`, it offers to copy the game to a folder
  of your own, or asks for admin rights at every game start.
- **The client patch alone:** put
  [hk4e-patch-universal](https://github.com/propanisen/hk4e-patch-universal) into the game
  yourself, as its README describes. Take the release made for your game version: v0.3.0 is
  for 7.2.0 only and does not work with 7.3.0. GCLauncher picks the right one by itself.

## Playing on Android

[**Grasscutter-Android**](https://github.com/propanisen/Grasscutter-Android) is a guide and build
script for an Android 7.3 app that asks for the server's address at every start and sends all
game traffic there. The game's download of about 80 GB can come from the server too, see
[Android download mirror](docs/setup.md#android-download-mirror).

## Accounts without the server console

Players create their account and change their password themselves on the server's account page,
`http://<server>:8088/account`, in 15 languages. **Register now** in the game's login window opens
it on Android and with GCLauncher 0.5.1 or newer. Details: [docs/setup.md](docs/setup.md#player-accounts).

## Quick start

You need Java 21, MongoDB, the resource pack and a patched 7.3.0 game client.

1. Download `grasscutter-7.3.0-<n>.zip` from the
   [latest release](https://github.com/propanisen/Grasscutter/releases/latest) and unpack it.
2. Put the resource pack into `resources/`:
   `git clone --depth 1 https://github.com/propanisen/Grasscutter-Resource.git resources`
3. Start the server once with `./ServerStart.sh` (Windows: `ServerStart.cmd`). It writes `config.json`.
4. Set `server.http.accessAddress` and `server.game.accessAddress` in `config.json` to the
   server's LAN IP, start it again, and open TCP `8088` and UDP `22101`.
5. Create an account at `http://<server>:8088/account` in a browser, or with `account create <name>`
   in the server console. Log in with that name and password. The first login on a new server
   takes longer (the server prepares the world once and caches it in `cache/`); later ones are
   quicker.

**Updating:** stop the server and run `./ServerUpdate.sh` (Windows: `ServerUpdate.cmd`). It
fetches the newest release, backs up the old files, keeps `config.json`, your changed `data/` files
and the database, and updates the resource pack.

> [!IMPORTANT]
> **Coming from v7.3.0-7 or older?** Your server folder has no update script yet, and `git pull`
> does not bring it (a server from the release zip is not a git folder). Get it once with the
> one-line command in [Updating](docs/setup.md#first-time-coming-from-v730-7-or-older), then run
> it. `start.sh` is now called `ServerStart.sh`.

**Coming from 7.2.0?** Accounts and save data carry over: back up the database, replace the jar
and the start scripts, keep the rest. Step by step, with going back:
[Moving to a new game version](docs/setup.md#moving-to-a-new-game-version-720--730).

The full guide, all settings (reward multiplier, Battle Pass, hiding menu icons), running it as a
service and updating are in [docs/setup.md](docs/setup.md).

## Documentation

Easy guides for playing and for your own server are in the
[**wiki**](https://github.com/propanisen/Grasscutter/wiki), together with the long quest lists.

- [docs/status.md](docs/status.md): what works and what does not, in detail.
- [docs/story.md](docs/story.md): how far the story gets, and known problems.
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

`grasscutter-7.3.0.jar` is written to the project root. Without `-PskipHandbook=1` the build also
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
`v7.3.0-2` publishes a release with the zip, the jar and `SHA256SUMS`; its notes are the matching
section of the changelog. The number after the dash counts releases for the same game version.

## Licence

Released under the **GNU General Public License v3.0**. See [`LICENSE`](LICENSE).

`LICENSE-ClassGraph.txt` is not this project's licence. ClassGraph is an MIT-licensed dependency
whose compiled classes ship inside `grasscutter-7.3.0.jar`, and MIT asks only that its notice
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

---

Unofficial fan project, not affiliated with HoYoverse. Never use the login of your official account
on a private server.
