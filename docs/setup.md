# Setting up the server

Everything needed to run your own server: what to install, the settings in `config.json`, running
it as a service and updating it. The short version is in the [README](../README.md#quick-start).

- [Requirements](#requirements)
- [Install](#install)
- [Player accounts](#player-accounts)
- [Settings](#settings)
  - [Quests](#quests)
  - [Rewards](#rewards)
  - [Battle Pass](#battle-pass)
  - [Feedback and community buttons](#feedback-and-community-buttons)
  - [Welcome mails](#welcome-mails)
  - [Birthday letters](#birthday-letters)
  - [Hiding Paimon menu icons](#hiding-paimon-menu-icons)
- [Running as a service](#running-as-a-service)
- [Updating](#updating)
- [Commands](#commands)

## Requirements

| | |
| --- | --- |
| Java | **Java 21** to run, **JDK 21** to build. |
| MongoDB | Community Server, running before the server starts. |
| Resources | The 7.2.0 resource pack from [Grasscutter-Resource](https://github.com/propanisen/Grasscutter-Resource), in `resources/` next to the jar. |
| Game client | The anime game with the emergency food, version 7.2.0 (`GenshinImpact.exe`), with a client patch that points it at your server, such as [hk4e-patch-universal](https://github.com/propanisen/hk4e-patch-universal). [GCLauncher](https://github.com/propanisen/GCLauncher) applies the patch and starts the game: through Proton on Linux, directly on Windows (Windows exe since 0.8.0, tested on a real Windows PC with a server on another machine). |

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

7. Create an account. Players can do this themselves in a browser, on PC or phone:

   ```text
   http://<server>:8088/account
   ```

   The page also changes the password. In the game, log in with that name and password.
   Inside the game, **Register now** opens the same page on Android, and on PC when the game
   is started with GCLauncher 0.5.1 or newer.
   The server console still works too: `account create <name>`, then log in with any password;
   on PC, the first password you enter becomes the account's password.
   To turn the page off, set `account.webRegistration` to `false`.

8. Log in. The first login on a new server is slower than later ones, which is normal: the first
   time a player enters the world, the server loads the world's scripts (about half a minute) and
   saves a map of the world to `cache/`, which later logins reuse. The game's own loading screen
   can also take about a minute when the game is on a hard disk.

## Player accounts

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

## Settings

All settings are in `config.json` next to the jar. Restart the server after editing it, unless
the setting says that `reload config` is enough. More technical settings are described in
[dev/config-layout.md](dev/config-layout.md).

### Quests

New configurations enable quests and open-world scripts. For an older `config.json` with an empty
quest log, check that `server.game.gameOptions.questing.enabled` and
`server.game.enableScriptInBigWorld` are both `true`, and keep `questing.triggerAllOnLogin` at
`false`.

While a quest step with a map marker runs, open-world enemies that do not belong to a quest are
not spawned within `server.game.gameOptions.questing.monsterFreeRadius` metres (default `100`)
of the place the step leads to. `0` turns it off. The server does not know the exact marker
position, which is client data; it uses the groups the step works with. Enemies that are already
standing there when the step starts stay until the area loads again.

### Rewards

To get more from rewards, set `server.game.gameOptions.rates.rewards` to a factor such as `4` or
`8`. Quest, chest, drop, gathering and Adventure Rank rewards then give that many times the Mora,
Primogems, experience and materials. Experience means Adventure EXP, Companionship EXP and the
character and weapon EXP materials such as Hero's Wit. Quest items, keys, oculi, characters and
equipment are not multiplied, and neither are purchases, crafting, mail or `give`. The two Battle
Pass tracks can have their own factor: `rates.battlePassFree` and `rates.battlePassPaid`, for
example `4` and `8`; `0` uses `rates.rewards`.

### Wish banners

By default there is one permanent Chronicle banner on which every 5-star can be picked (see
[differences.md](differences.md#wishes)). Instead, the server can play the event banners of every
version from 1.0 on, one after another and the same for every player: a new one each week,
starting with Venti, together with the standard and beginner banners. Switch it on under
`server.game.gameOptions`:

```json
"bannerRotation": {
  "enabled": true,
  "start": "",
  "weeks": 1,
  "loop": true
}
```

The banners come from `Banners.rotation.json` in the server jar, which then replaces the
Chronicle banner. Banners with the same `beginTime` form one phase, such as a character banner and
its weapon banner. The phases keep the order of their `beginTime`; the
dates themselves no longer matter. From `start` on, each phase runs for `weeks` weeks. Leave
`start` empty and the server fills in the day it first runs with the rotation on (04:00 UTC), so
a new server always begins with the first banner; or set a time such as `2026-12-02T04:00:00Z`. After the
last phase the rotation starts over, or with `loop: false` it stays on the last phase. The
standard banner is always there. With `enabled: false` (the default) the Chronicle banner of
`Banners.json` is used.

### Battle Pass

The Battle Pass window does not work with the 7.2 client yet (see
[status.md](status.md#shop-and-wishes)). Set `server.game.gameOptions.battlePassEnabled` to
`false` to remove it from the Paimon menu; it takes effect at each player's next login. Hiding its
icon (ID 3, below) also works.

This server has no shop to buy the paid Battle Pass track in. Set
`server.game.gameOptions.battlePassPaidForAll` to `true` to give it to every player, or unlock it
for one player with the command `battlepass paid on`.

The `battlepass planmode` and `battlepass planflags` commands switch details of the reward plans
without a rebuild, to test new ideas for the window.

### Feedback and community buttons

The game's feedback button opens the server's own page at `/feedback`, and the community button
opens this project on GitHub. `server.dispatch.feedbackUrl` and `server.dispatch.communityUrl`
point them elsewhere.

### Welcome mails

A new player gets the welcome mail from `server.game.joinOptions.welcomeMail` (1,000,000
Primogems and 10,000,000 Mora), then each mail in `server.game.joinOptions.extraWelcomeMails`
on its own. By default that is one mail with 100,000 Genesis Crystals, since outfits in the shop
cost Genesis Crystals and this server has no way to buy them. Each mail has `title`, `content`,
`sender` and `items` (`itemId`, `itemCount`); set `extraWelcomeMails` to `[]` to send none.
Players who already exist do not get them; send them a mail with `sendMail` instead.

### Birthday letters

On a character's birthday every player gets their letter with a small gift. The letters are in
`data/BirthdayLetters.json`; `birthdayMail.characterLetters` turns them off.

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

### Android download mirror

The Android 7.2 client downloads about 78 GB of game files after the first login. With
`server.http.mirrorPath` set to a folder (for example `"/opt/gc-mirror"`), the server serves that
folder at `/mirror`, and the Android region file sends the client there instead of to the
official download server. Left empty, the client downloads from the official server. How to fill
the folder is in [tools/android-mirror-7.2.0](../tools/android-mirror-7.2.0/README.md); the app
itself is built with [Grasscutter-Android](https://github.com/propanisen/Grasscutter-Android).

## Running as a service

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

## Updating

Stop the server, replace `grasscutter-7.2.0.jar` with the one from the new release, and start it
again. `config.json`, `data/`, `resources/` and the database are kept. Update the resource pack with
`git -C resources pull`.

## Commands

In-game commands start with `/`; in the server console the `/` is left out. `help` lists commands,
`help <command> [subcommand...]` shows syntax and aliases. The console supports Tab completion and
shows the matching syntax for invalid arguments.

Player selectors: `@UID`, `username@`, or `username@UID`. Account management is console-only.

Players without permissions can use `/gm`. The server's chat message at every login
(`joinOptions.welcomeMessage`) and the first welcome mail point to `/gm help`.

| Command | What it does |
| --- | --- |
| `/gm help` | Lists what a player can do on this server: the `/gm` commands and every other command their account may use. |
| `/gm oculus status` | Oculi collected and left, per region. |
| `/gm oculus offer` | Offers the oculi in the bag to the Statue of The Seven of the region you stand in, as the statue's menu does: the statue levels up, with its rewards, quest step and achievements. For when the statue's menu shows no offering. |
| `/gm oculus collect <region\|all>` | Collects every oculus of a region, or of all regions: they disappear from the map, do not come back, and go into the bag. Regions: `mondstadt`, `liyue`, `dragonspine`, `inazuma`, `chasm`, `sumeru`, `fontaine`, `natlan`, `nodkrai`, `snezhnaya`, `other`. |

The oculi come from the scene scripts in the resource pack; regions whose oculi are missing there
(Sumeru has only 2) cannot be collected in full. An admin can run it for another player with the
`player.gm.others` permission, e.g. `gm oculus collect all @10001` in the console.

```text
help teleport pos
give 202 --amount 3 @10001
```

See the [CLI guide](dev/cli-picocli-migration.md) and the
[command API v5 guide](dev/plugin-command-api-v5.md) for plugins.
