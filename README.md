# Grasscutter 7.2.0

A private server for Genshin Impact **7.2.0**, made for playing the story.

> This is a research and preservation project. It is not affiliated with, endorsed by, or
> connected to HoYoverse / miHoYo in any way, and it is not for commercial use. Never use the
> credentials of an official account with a private server.

The focus is **the story**: quests, cutscenes and the world should work from the prologue on, and
progress is kept across sessions, so you can stop and continue where you left off. Bugs found while
playing are fixed here, with a test for each fix where possible. See
[Story progress](#story-progress) for how far it gets.

> [!WARNING]
> 7.2 support is still in progress and many things are missing or broken.
> [docs/protocol-7.2-gaps.md](docs/protocol-7.2-gaps.md) lists protocol messages and fields that
> are still missing.

## Playing on Linux: GCLauncher

[**GCLauncher**](https://github.com/propanisen/GCLauncher) is the launcher that goes with this
server. It keeps a list of your servers and shows whether they are online, downloads and applies
the client patch, and starts the game through Proton, with one **Launch** button. Point it at your
game folder, add your server's address, and play.

On Windows, use the client patch directly; see [Requirements](#requirements).

## Story progress

Progress is checked in two ways: by playing in the game, and by an automatic story walk on the
server.

**Played in the game.** The project has only just started. A new account gets through the start
of the Prologue, and after logging out and back in the game continues where it stopped. If a quest
gets stuck for you, please open an issue with the quest name and the step it shows.

**Automatic story walk.**
[`StoryWalkTest`](src/test/java/emu/grasscutter/game/quest/StoryWalkTest.java) creates a new
player with the real resource pack and plays every quest step the way the client reports it:
cutscene watched, area entered, NPC talked to, item picked up or handed over, and so on. Where
the player picks what to hand over and the story branches on it, the walk takes the first choice. When a quest asks for a
higher Adventure Rank than the quest rewards gave, the walk raises it, as a player would by
exploring. It checks the server's side of the story, meaning that each step starts and the next
quest follows. It cannot check fights, scene scripts or what the client shows, so a passing walk
does not prove that a chapter plays well. The latest walk:

| Part of the story | Server-side quest chain |
| --- | --- |
| Prologue Act I, from waking up to *First Stage Ended* | complete |
| Prologue Act II, *Shadow Over Mondstadt* to *Reunion With the Dragon* | complete, 2 fights skipped |
| Prologue Act III, *Hurdle* to *When the Wind Dies Down* | complete, 2 fights skipped |
| Amber's and Razor's Story Quests (from AR 8 and AR 21) | complete, 4 fights skipped |
| Chapter I Act I, *Rite of Descension* to *Dust to Dust* | complete, 1 fight skipped |
| Chapter I Act II, *An Organization Known as Wangsheng* to *Zhongli's Treat* | complete, 1 fight skipped |
| Chapter I Act III, *The Floating Palace* to *The Fond Farewell* | complete, 3 fights skipped |
| Interlude *Bough Keeper: Dainsleif* | complete |
| Chapter I Act IV, *Involuntary Sacrifice* to *A Soul Set Apart* | complete |
| Chapter II Act I (Inazuma, from AR 30), *A Path Through the Storm* to *A Flower Blooms in a Prison* | complete, 1 fight skipped |
| Yoimiya's Story Quest, *The Firework Girl's Strange Stories* to *Together Under the Fireworks* | complete |
| Ayaka's Story Quest, *A Private Commission* to *With You* | complete |
| Chapter II Act II, *Amidst Stormy Judgment* | complete |
| Chapter II Act III, *In the Name of the Resistance* to *Wishes* | complete, 2 fights skipped |
| Chapter II Act IV (Liyue), *Jade Chamber Rising* to *Where the Heart Finds Rest* | complete |
| Interlude Chapter Act II, *In the Depths, an Unexpected Reunion* to *The Black Serpent Knights' Glory* | complete |
| Interlude Chapter Act III, *The Unexpected Guest* to *At Tunnel's End, Light* | complete |
| Chapter III Act I (Sumeru, from AR 35), *A Forest of Change* to *Ever So Close* | complete |
| Chapter III Act II, *The Coming of the Sabzeruz Festival* to *The End of the Sabzeruz Festival* | complete |
| Chapter III Act III, *Like a Triumphant Hero* to *The Four at Loggerheads* | complete |
| Chapter III Act IV, *The Missing Village Keepers* to *Secret of the Scorching Desert* | complete |
| Chapter III Act V, *Through the Predawn Night* to *A Toast to Victory* | complete |
| Chapter III Act VI, *The Night-Bird Falls at the Curtain's Call*, and Chapter IV (Fontaine) | do not start: their first steps have no start condition in any data the server has |

In total the walk finishes about 4690 quest steps and 735 main quests (story, Story Quests and
world quests), and ends at Adventure Rank 47.

The main known gap is lost start conditions. In the 7.2 data, many quest steps wait for
"quest 0", which no player can finish. The server puts back the conditions of older game data
where it still has them: from the 3.7 data
(`src/main/resources/quests/restored_accept_conditions.json`), from the 5.0 data
(`restored_accept_conditions_5_0.json`) and from a community 6.5 resource pack
(`restored_accept_conditions_6_5.json`). Since game 3.0 the client data no longer carries these
conditions at all, so steps newer than all three sources cannot be restored from data.

Two more gaps come from the same data loss:

- **Talks that never appear.** Some steps finish on a talk that the game only offers while a
  later step is running, but that later step waits for the first one. The 6.5 conditions of
  these quests are put back (`talk_deadlock_6_5.json`). Where 6.5 has nothing, the later step
  starts as soon as the first one runs (`talk_deadlock_derived.json`). On login the server
  checks waiting steps again, so existing saves pick up corrected conditions.
- **Missing quest actions.** The 7.2 data lost the actions of about 4500 steps that spawn
  chests, monsters or NPCs. They are put back from the 6.5 data (`restored_execs_6_5.json`).
  A step that was already running before an update does not run them again.

The walk fires talks directly and does not check when the game would offer them, so it cannot
find talks that never appear. Steps that need a quest item the player picks up in the world
also stay waiting in the walk.

To run it yourself, with MongoDB
running and `resources/` in place:

```sh
GRASSCUTTER_STORY_TEST=1 ./gradlew test -PskipHandbook=1 --tests '*StoryWalkTest'
```

The report is written to `build/story-walk.txt`.

## Requirements

| | |
| --- | --- |
| Java | **Java 21** to run, **JDK 21** to build. |
| MongoDB | Community Server, running before the server starts. |
| Resources | The 7.2.0 resource pack from [Grasscutter-Resource](https://github.com/propanisen/Grasscutter-Resource), in `resources/` next to the jar. |
| Game client | Genshin Impact 7.2.0 with a client patch that points it at your server, such as [hk4e-patch-universal](https://github.com/propanisen/hk4e-patch-universal). On Linux, [GCLauncher](#playing-on-linux-gclauncher) applies the patch and starts the game through Proton. |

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

To get more from rewards, set `server.game.gameOptions.rates.rewards` to a factor such as `4` or
`8`. Quest, chest, drop and Adventure Rank rewards then give that many times the Mora, Primogems,
experience and materials. Quest items, keys, characters and equipment are not multiplied.
The two Battle Pass tracks can have their own factor: `rates.battlePassFree` and
`rates.battlePassPaid`, for example `4` and `8`.

This server has no shop to buy the paid Battle Pass track in. Set
`server.game.gameOptions.battlePassPaidForAll` to `true` to give it to every player, or unlock it
for one player with the command `battlepass paid on`.

**Known issue:** the Battle Pass window does not work with the 7.2 client yet. The season, level
and points show, but the reward track stays empty and no button in the window reacts, so the only
way out is to close the game. Its packets match the 7.2 client protocol (checked against
[capyb2222/genshin-protocol](https://github.com/capyb2222/genshin-protocol), OSRELWin7.2.0), and
the client sends nothing after marking the pass as viewed, so the window breaks on a value the
server does not know yet. The `battlepass planmode` and `battlepass planflags` switches help to
test new ideas without a rebuild.
Set `server.game.gameOptions.battlePassEnabled` to `false` to remove it from the Paimon menu; it
takes effect at each player's next login. Hiding its icon (ID 3, below) also works.

### Hiding Paimon menu icons

`server.dispatch.hiddenMenuIcons` lists the Paimon menu icons the client hides. The default
`[40, 41, 42]` hides the cloud gaming entry. `reload config` applies a change without a restart;
players see it the next time they start the game (logging in again is not enough). The IDs in the
7.2 client:

| ID | Icon | ID | Icon |
|---|---|---|---|
| 1 | Wish | 13 | Friends |
| 2 | Shop | 14 | Character Archive |
| 3 | Battle Pass | 15 | Characters |
| 4 | Notices (left bar) | 16 | Events |
| 5 | Mail (left bar) | 17 | Co-Op Mode |
| 6 | Time (left bar) | 24 | Achievements |
| 7 | Community | 25 | Photo mode (left bar) |
| 8 | Version highlights | 30 | Adventurer Handbook |
| 9 | Feedback | 38 | Survey |
| 10 | Quests | 40 | Cloud gaming |
| 11 | Map | | |
| 12 | Party Setup | | |

Inventory, Adventurer License, Settings and the two Miliastra entries cannot be hidden this way. To
hide the Battle Pass and the community, highlights, feedback and survey buttons, use
`[3, 7, 8, 9, 38, 40, 41, 42]`.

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

## Releases and changes

What changed in each release is in [CHANGELOG.md](CHANGELOG.md) and in the
[release notes](https://github.com/propanisen/Grasscutter/releases).

Every push and pull request is built and tested by GitHub Actions. Pushing a tag such as
`v7.2.0-2` publishes a release with the zip, the jar and `SHA256SUMS`; its notes are the matching
section of the changelog. The number after the dash counts releases for the same game version.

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
