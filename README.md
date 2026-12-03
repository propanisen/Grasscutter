# Grasscutter 7.2.0

A private server for Genshin Impact **7.2.0**.

> This is a research and preservation project. It is not affiliated with, endorsed by, or
> connected to HoYoverse / miHoYo in any way, and it is not for commercial use. Never use the
> credentials of an official account with a private server.

The focus is **playing the story**: quests, cutscenes and the world should work from the prologue
on, and progress is kept across sessions. Bugs found while playing are fixed here, with a test
for each fix where possible.

> [!WARNING]
> 7.2 support is still in progress and many things are missing or broken.
> [docs/protocol-7.2-gaps.md](docs/protocol-7.2-gaps.md) lists protocol messages and fields that
> are still missing.

## Requirements

| | |
| --- | --- |
| Java | **Java 21** to run, **JDK 21** to build. |
| MongoDB | Community Server, running before the server starts. |
| Resources | The 7.2.0 resource pack from [Grasscutter-Resource](https://github.com/propanisen/Grasscutter-Resource), in `resources/` next to the jar. |
| Game client | Genshin Impact 7.2.0 with a client patch that points it at your server, such as [hk4e-patch-universal](https://github.com/propanisen/hk4e-patch-universal). On Linux, [GCLauncher](https://github.com/propanisen/GCLauncher) applies the patch and starts the game through Proton. |

The server runs anywhere Java 21 does. These instructions use Debian/Ubuntu; it is developed and
played on a Debian 13 container.

## Install

1. Install Java 21 and MongoDB, and start MongoDB:

   ```sh
   sudo apt install openjdk-21-jre-headless
   # MongoDB: follow https://www.mongodb.com/docs/manual/administration/install-on-linux/
   sudo systemctl enable --now mongod
   ```

2. Download `grasscutter-7.2.0-<n>.zip` from the
   [latest release](https://github.com/propanisen/Grasscutter/releases/latest) and unpack it, for
   example to `/opt/grasscutter`. It contains the jar, the `data/` folder and start scripts.

3. Put the resource pack into `resources/`:

   ```sh
   cd /opt/grasscutter
   git clone --depth 1 https://github.com/propanisen/Grasscutter-Resource.git resources
   ```

4. Start the server once with `./start.sh` (Windows: `ServerStart.cmd`). It writes `config.json`.
   Stop it with `stop`.

5. Set the address that game clients connect to. In `config.json`, set both
   `server.http.accessAddress` and `server.game.accessAddress` to the server's LAN IP (for example
   `192.168.1.30`). With the default `127.0.0.1`, login works only on the server machine itself.

6. Start it again. The dispatch server listens on TCP `8088`, the game server on UDP `22101`.
   Open both in your firewall.

7. Create an account in the server console. Accounts are not created automatically:

   ```text
   account create <name>
   ```

   In the game, log in with that name and any password.

New configurations enable quests and open-world scripts. For an older `config.json` with an empty
quest log, check that `server.game.gameOptions.questing.enabled` and
`server.game.enableScriptInBigWorld` are both `true`, and keep `questing.triggerAllOnLogin` at
`false`. Restart after editing.

### Running as a service

To keep the server running in the background with its console reachable, run it in `tmux` from a
systemd unit, for example `/etc/systemd/system/grasscutter.service`:

```ini
[Unit]
Description=Grasscutter 7.2.0
After=network-online.target mongod.service
Requires=mongod.service

[Service]
Type=forking
WorkingDirectory=/opt/grasscutter
ExecStart=/usr/bin/tmux new-session -d -s grasscutter "/opt/grasscutter/start.sh"
ExecStop=/usr/bin/tmux send-keys -t grasscutter "stop" Enter
ExecStopPost=/bin/sleep 5
ExecStopPost=-/usr/bin/tmux kill-session -t grasscutter

[Install]
WantedBy=multi-user.target
```

```sh
sudo systemctl enable --now grasscutter
tmux attach -t grasscutter   # console; leave it with Ctrl+B, then D
```

### Updating

Stop the server, replace `grasscutter-7.2.0.jar` with the one from the new release, and start it
again. `config.json`, `data/`, `resources/` and the database are kept. Update the resource pack with
`git -C resources pull`.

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

Every push and pull request is built and tested by GitHub Actions. Pushing a tag such as
`v7.2.0-2` publishes a release with the zip, the jar and `SHA256SUMS`. The number after the dash
counts releases for the same game version.

## Commands

In-game commands start with `/`; in the server console the `/` is left out. `help` lists commands,
`help <command> [subcommand...]` shows syntax and aliases. The console supports Tab completion and
shows the matching syntax for invalid arguments.

Player selectors: `@UID`, `username@`, or `username@UID`. Account management is console-only.

```text
help teleport pos
give 202 --amount 3 @10001
```

See the [CLI guide](docs/cli-picocli-migration.md) and the
[command API v5 guide](docs/plugin-command-api-v5.md) for plugins.

## Fixes in this project

| Fix | Symptom it solves |
| --- | --- |
| No-args constructors for every persisted (`@Entity`) type: `QuestGroupSuite`, `BargainRecord`, `ItemGiveRecord`, `CityInfoData`, `MusicGameBeatmap` | After playing once, logging in again failed: the client showed an error and returned to the login screen, and the server logged `Loading quests for uid … failed` with `No suitable constructor found`. `MorphiaEntityScanTest` now checks every `@Entity` class. |
| Branding and defaults | Welcome message, welcome mail, console prompt, web console and the in-game UID watermark say Grasscutter 7.2.0. |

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
