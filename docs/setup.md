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
| System | Linux or Windows. The card game needs a 64-bit Intel or AMD processor (x86-64). |
| MongoDB | Community Server, running before the server starts. |
| Resources | The resource pack from [Grasscutter-Resource](https://github.com/propanisen/Grasscutter-Resource), in `resources/` next to the jar. |
| Game client | The anime game, version 7.3.0 (`GenshinImpact.exe`), with a client patch (see below). |

**Client patch:** it points the game at your server, for example
[hk4e-patch-universal](https://github.com/propanisen/hk4e-patch-universal).
[GCLauncher](https://github.com/propanisen/GCLauncher) applies it and starts the game, through
Proton on Linux and directly on Windows.

**Getting the 7.3.0 client:** [tools/windows-client-7.3.0.py](../tools/windows-client-7.3.0.py)
downloads the Windows client 7.3.0 from the official download server, the same files the official
launcher fetches. It checks every piece against its md5, and running it again after a stop goes on
where it stopped. It works only while the official server still hands out 7.3.0.

```bash
python3 tools/windows-client-7.3.0.py "/path/to/7.3.0" --languages en
```

The game is about 143 GB, each voice language 15–19 GB more (`en`, `ja`, `ko`, `zh`, `all` or
`none`; without `--languages` it asks). Needs Python 3.8+ and zstd support: built into Python 3.14,
older versions need `pip install zstandard`. Tested with a full download.

The server runs anywhere Java 21 does. These instructions use Debian/Ubuntu; it is developed and
played on a Debian 13 container.

## Install

1. Install Java 21 and MongoDB, and start MongoDB:

   ```sh
   sudo apt install openjdk-21-jre-headless
   # MongoDB: follow https://www.mongodb.com/docs/manual/administration/install-on-linux/
   sudo systemctl enable --now mongod
   ```

2. Download `grasscutter-7.3.0-<n>.zip` from the
   [latest release](https://github.com/propanisen/Grasscutter/releases/latest) and unpack it, for
   example to `/opt/grasscutter`. It contains the jar, the `data/` folder and start scripts.

3. Put the resource pack into `resources/`:

   ```sh
   cd /opt/grasscutter
   git clone --depth 1 https://github.com/propanisen/Grasscutter-Resource.git resources
   ```

4. Start the server once with `./ServerStart.sh` (Windows: `ServerStart.cmd`). It writes `config.json`.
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

### Server time zone

By default, daily, weekly and monthly changes (commissions, shops, bosses, Spiral Abyss,
Imaginarium Theater, card game, teapot) happen at 4:00. `server.game.gameOptions.serverTimeZone` says in which time zone
(default `Asia/Shanghai`): for example `UTC+1` for Europe, `UTC-5` for America, or a name with
daylight saving time such as `Europe/Berlin`. Countdowns in the game follow it.

### Spiral Abyss reset

The default reset cadence is unchanged: the chosen (pinned or newest playable) schedule resets
on its resource-defined window or, otherwise, the 16th of each month at 04:00. Automatic rotation
(`tower.rotate: true`, without a pinned schedule) changes the layout daily at 04:00.

To override the cadence, set the following fields in `server.game.gameOptions.tower`, for example:

```json
"resetUnit": "weeks",
"resetInterval": 2,
"resetStart": "2027-01-04T04:00"
```

This resets every two weeks on Monday at 04:00 in `serverTimeZone`. With rotation enabled, the
next playable layout is selected at each reset. A pinned schedule stays pinned; otherwise
`rotate: false` keeps the newest playable layout.

Use `"months"`, `"weeks"` or `"hours"` for `resetUnit` and a positive whole number for
`resetInterval`. Months and weeks follow the local calendar; a monthly anchor on the 31st
uses the last day of a shorter month without drifting in subsequent months. Hours are elapsed
time (84 hours is 3.5 days), so a 24-hour interval can move by an hour on the local clock
after a daylight saving transition. Calendar gaps move forward by the gap; repeated local
times use the earlier offset.

The optional `resetStart` is the first reset, written as an ISO local date and time in
`serverTimeZone`. Before a future start, native cadence remains active; at the start the
configured cadence takes over (rotating layouts begin at the first entry of the rotation pool).
An empty start uses a fixed anchor at 04:00: January 16, 1970 for months, Monday January 5,
1970 for weeks, or January 1, 1970 for hours. This keeps the phase stable across restarts.
An empty unit keeps the native cadence; malformed or out-of-range settings also fall back
to native with a warning. The custom window must fit the supported 32-bit timestamp range.
An active custom cadence overrides resource-defined windows. Changing an established interval,
anchor or time zone can begin a new progress period immediately. A reset also applies to players who
are in the Abyss at that moment, so avoid very short intervals.

### Story Keys

Story Keys open character Story Quests and Hangout Events. Every player always has at least
`server.game.gameOptions.storyKeys` of them (default `8`): used ones come back at once. `0` turns
this off, then keys only come from rewards and `give`.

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
  "hours": 0,
  "loop": true,
  "chronicle": true,
  "weaponBanners": false
}
```

The banners come from `Banners.rotation.json` in the server jar, which then takes the place of
`Banners.json`. Banners with the same `beginTime` form one phase, such as a character banner and
its weapon banner. The phases keep the order of their `beginTime`; the
dates themselves no longer matter. From `start` on, each phase runs for `weeks` weeks plus
`hours` hours. Either can be omitted or set to zero. For example, `hours: 84` with no weeks
gives a three-and-a-half-day phase, and `weeks: 1, hours: 24` gives eight days. Non-positive
values contribute nothing; if both are absent or non-positive the duration is one week, as before.
These are elapsed hours, independent of daylight saving time. Changing a duration in an existing
rotation recalculates the current phase from the saved start time. Leave
`start` empty and the server fills in the day it first runs with the rotation on (04:00 UTC), so
a new server always begins with the first banner; or set a time such as `2026-12-02T04:00:00Z`. After the
last phase the rotation starts over, or with `loop: false` it stays on the last phase. The
standard banner is always there. With `chronicle: true` (the default) the Chronicle banner of
`Banners.json` stays as an extra tab between the rotating banners and the standard banner, so any
5-star can still be chosen. The event weapon banners are left out unless `weaponBanners` is
`true`. With `enabled: false` (the default) the Chronicle banner of
`Banners.json` is used.

### Events

The events the server offers come from `ActivityConfig.json` in the server jar. To leave some
out, for example ones that do not work yet, list their ids under `server.game.gameOptions`:

```json
"disabledActivities": [5349, 5269]
```

5349 is the Starlit Gala (a Miliastra Wonderland banner), 5269 Stygian Onslaught; the ids of
all of them are in `ActivityConfig.json`. The server logs each event it leaves out when it starts.
Some entries of the events page do not come from this list, and this option does not remove them.

### Miliastra Wonderland

Every account gets one mail from Paimon with the currencies of the Wonderland:
`server.game.gameOptions.miliastraStartCurrency` is the amount of each (default `1000000`; `0`
sends no mail). Sender, title and text are in `server.game.joinOptions.wonderlandMail`. `/give` also
takes the currencies: 231, 232 (for the event wishes) and 233 (for the standard wish).

To go into the Wonderland hall, players use `/gm wonderland`. "Return to Teyvat" in the hall leads
back.

**The level editor.** "My Miliastra Wonderland" needs an official extra program on the PC of every
player who wants to try a level there, the Miliastra Sandbox (about 550 MB). GCLauncher 0.11.7 and
newer installs it by itself. The package comes from your server only, so type
once in the server console:

```
editor download
```

This puts the package into `data/editor/`. **Do it soon:** the official address can stop offering
7.3.0 when the next game version is out. Everything else, also for your players:
[The level editor](level-editor.md).

### Battle Pass

The Battle Pass works in part, see [status.md](status.md#shop-and-wishes). To remove it from the
Paimon menu, set `server.game.gameOptions.battlePassEnabled` to `false`; it takes effect at each
player's next login. Hiding its icon (ID 3, below) also works.

This server has no shop to buy the paid Battle Pass track in. Set
`server.game.gameOptions.battlePassPaidForAll` to `true` to give it to every player, or unlock it
for one player with the command `battlepass paid on`.

The `battlepass planmode` and `battlepass planflags` commands switch details of the reward plans
without a rebuild, to test new ideas for the window.

### Gift shop and crystals

The shop in the Paimon menu sells Genesis Crystals and the Blessing of the Welkin Moon for Mora, and
rare items of past events for Primogems. The settings are in `server.game.gameOptions.giftShop`:

| Setting | Default | What it does |
| --- | --- | --- |
| `enabled` | `true` | Rare items and the Blessing |
| `crystals` | `true` | Packs of Genesis Crystals (PC only) |
| `crystalCostMora` | `[2000, 10000, 30000, 60000, 100000, 200000]` | Price of the six packs, `0` is free |
| `pricePrimogems` | `1000` | Price of a rare item |
| `blessingCostMora` | `10000` | Price of the Blessing for 30 days |
| `blessingDailyPrimogems` | `90` | Primogems per day, for example `10000`. `rates.rewards` does not change it. |

The rare items are listed in `Server/gift_shop.json` of the resource pack. An item with its own price
gets `"primogems"` there. The game reads the Mora prices once, so restart the game after a change.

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

### Game data for the clients

**Recommended for PC and Android.** The game downloads extra data after the first login. The server
can hand it out itself, so players need no official account for it. You get the data once with the
official game and your own account; a script then copies it into a folder on the server.

| | PC (Windows client) | Android |
|---|---|---|
| Size | about 750 MB | about 1.3 GB game data, about 80 GB with graphics, audio and videos |
| Script | `tools/windows-hotfix-mirror.py` | `mirror.py` from Grasscutter-Android |
| Guide | [Windows hotfix data](#windows-hotfix-data) | [Android download mirror](#android-download-mirror) |
| Without it | Works: the client keeps the data it was installed with | Not tested. Graphics, audio and videos can come from the official server; the script knows no download address for the game data |

Both use the same folder: set `server.http.mirrorPath` to it (for example `"/opt/gc-mirror"`), and
the server serves it at `/mirror`.

The PC installation already holds the complete game data, and the download only updates it. The
Android app is small and loads almost everything after the login. The server names fixed data
versions to it, so without the mirror the download probably stops there; this is not tested.

**For players:** this download is normal. It comes from the server you play on and happens once,
until the server gets newer data.

#### Android download mirror

With the mirror set up, the Android region file sends the client to your server instead of to the
official download server. The app itself is built with
[Grasscutter-Android](https://github.com/propanisen/Grasscutter-Android).

To fill the folder, use `mirror.py` from Grasscutter-Android's
[server-mirror](https://github.com/propanisen/Grasscutter-Android/tree/main/server-mirror) folder
(Python 3, Linux, Windows or macOS):

```sh
cd Grasscutter-Android/server-mirror
python3 mirror.py --to /opt/gc-mirror
```

- It guides you through everything. First it asks where the game data (about 1.3 GB) comes from,
  because that part cannot be downloaded: the folder of the Windows game 7.3.0 is enough (not tested
  on a phone yet), or a phone over USB or Waydroid with the official game (both need adb).
- It asks which voice languages the mirror gets, then copies or downloads graphics, audio and
  videos. At the end it writes the region file `OSRELAndroid7.3.0.json`: copy it into the server's
  folder `data/version/7.3.0`.
- With a phone or Waydroid, **install the official game there first**, in the version you want, and
  **always pick "Full Resources"** in its download menu. No root is needed.
- Details and all options: [server-mirror/README.md](https://github.com/propanisen/Grasscutter-Android/blob/main/server-mirror/README.md).

#### Windows hotfix data

Tested with 7.3.0: a client without the hotfix downloads it from the mirror and passes its file
check. It does not fix the Miliastra outfit screen ("No clothes available").

After the release, the official servers hand out extra data on top of the installed client
(about 750 MB for 7.3.0). A client that only ever connects to this server never gets it. The
server admin can download it once and hand it out from the same `/mirror` folder as the Android
data (`server.http.mirrorPath` must be set).

**First start the official game once yourself.** The data only exists after that download; the
script below cannot fetch it on its own, and players get it only after you have done this.

1. Start the game once **without any patch** (official launcher, or `GenshinImpact.exe` straight
   from the game folder, with the Grasscutter patch turned off), log in with your own account and
   wait until the resource download has finished. Close the game at the login screen.
2. Run, with the server's folders:

   ```sh
   python3 tools/windows-hotfix-mirror.py <game folder> --mirror /opt/gc-mirror --data /opt/grasscutter/data
   ```

   It copies the downloaded files from `GenshinImpact_Data/Persistent` into the mirror and writes
   `data/version/7.3.0/OSRELWin7.3.0.json`. The server reads that file at every login, so no
   restart is needed. If the game runs on another computer, run the script there with local
   folders and copy the two results to the server.

Do this again after each official hotfix.

The release also ships this region file, switched off, as
`data/version/7.3.0/OSRELWin7.3.0.json.disabled`. It was made from the official hotfix of
December 2026 (resource revision 50108615, data revision 50111167, silence data 49615968). It
works only when the mirror holds exactly these files, so normally let the script write the file.
To switch it on by hand, rename it to `OSRELWin7.3.0.json`; to switch the hotfix off again, rename
it back or delete it.

## Running as a service

To keep the server running in the background with its console reachable, run it in `tmux` from a
systemd unit, for example `/etc/systemd/system/grasscutter.service`:

```ini
[Unit]
Description=Grasscutter 7.3.0
After=network-online.target mongod.service
Requires=mongod.service

[Service]
Type=forking
WorkingDirectory=/opt/grasscutter
ExecStart=/usr/bin/tmux new-session -d -s grasscutter "/opt/grasscutter/ServerStart.sh"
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

> [!IMPORTANT]
> **Update script, new in v7.3.0-8.** Coming from v7.3.0-7 or older, your server folder has no
> `ServerUpdate.sh` / `ServerUpdate.cmd` yet. `git pull` does not bring them: a server unpacked
> from the release zip is not a git folder. Get the script once as shown under
> [First time](#first-time-coming-from-v730-7-or-older) below; after that it updates itself
> with every release.

Stop the server, then run the update script in the server folder:

```sh
./ServerUpdate.sh          # Windows: ServerUpdate.cmd
```

It asks GitHub for the newest release and does the rest:

- downloads the release zip and checks it against `SHA256SUMS`;
- shows the important notes of the release (for example when the database changes) and asks
  before it changes anything;
- backs up the old jar, start scripts and changed `data/` files to `backups/<date>-before-<tag>/`;
- replaces the jar, the start and update scripts and the README;
- updates `data/`: a file you have not changed is replaced. A file you changed is kept, and the
  release version is put next to it as `<name>.new` to compare;
- runs `git -C resources pull` when `resources/` is a git clone.

**Server and resource pack belong together.** Since v7.3.0-13 the spawns, chests and drops come from
the pack (`resources/Server/`). With an older pack they are missing, so replace a pack from a zip by
hand at every update. The old copies in `data/` can be deleted; the server names them at the start.

The script never touches `config.json`, the database, `plugins/` and keys. When a release has new
options, the server adds them to `config.json` at its next start, with values that change nothing,
and keeps the file before as `config.json.old`. `./ServerUpdate.sh --check`
(Windows: `ServerUpdate.cmd -Check`) only says whether a newer release exists; `--yes` (`-Yes`)
skips the questions. To go back, copy the files from the backup folder into the server folder.

The script knows which data files you changed only from its second run on. On the first run every
`data/` file that differs from the release is replaced; the old one is in the backup folder.

### First time, coming from v7.3.0-7 or older

These versions have no update script yet. Get it once in the server folder:

```sh
curl -fsSL -o ServerUpdate.sh https://raw.githubusercontent.com/propanisen/Grasscutter/main/ServerUpdate.sh
sh ServerUpdate.sh
```

On Windows, in PowerShell in the server folder:

```powershell
Invoke-WebRequest -OutFile ServerUpdate.cmd https://raw.githubusercontent.com/propanisen/Grasscutter/main/ServerUpdate.cmd
.\ServerUpdate.cmd
```

The script is also attached to every release. From then on each update brings the newest script
along. `start.sh` was renamed to `ServerStart.sh`; an old `start.sh` stays in place for services
that still call it.

**By hand:** replace `grasscutter-7.3.0.jar` with the one from the new release, keep `config.json`,
`data/` and the database, and update the resource pack while the server is stopped:

```sh
git -C resources pull
```

The release notes say when a version needs new game data.

### Moving to a new game version (7.2.0 → 7.3.0)

A server follows one game version. When it moves to a new one, every player needs the new game
client too. Accounts and save data carry over: the database of a 7.2.0 server works with 7.3.0
unchanged (tested with a copy of a 7.2.0 database).

**Before you start**

- Tell your players. Once the server runs 7.3.0, a 7.2.0 client can no longer connect.
- Players: keep a copy of your 7.2.0 game, then get 7.3.0 (see *For the players* below).

**Steps on the server**

1. Stop the server (`stop` in the console, or `sudo systemctl stop grasscutter`).
2. Back up the database and the server folder. The database name is `databaseInfo.server.collection`
   in `config.json` (default `grasscutter`):

   ```sh
   mongodump --db grasscutter --out backup-7.2.0
   cp -a /opt/grasscutter /opt/grasscutter-7.2.0-backup
   ```

3. Download `grasscutter-7.3.0-<n>.zip` from the
   [releases](https://github.com/propanisen/Grasscutter/releases) and unpack it somewhere else.
4. Copy these files from it into the server folder:
   - `grasscutter-7.3.0.jar`. You can delete `grasscutter-7.2.0.jar` afterwards.
   - `ServerStart.sh` (called `start.sh` before v7.3.0-8) and `ServerStart.cmd`. They start the new jar. If you start the server another way,
     change `grasscutter-7.2.0.jar` to `grasscutter-7.3.0.jar` there.
5. Keep `config.json`, `resources/` and the database. Keep `data/` if you changed files in it;
   otherwise you can take the `data/` folder of the new zip.
6. Update the resource pack: `git -C resources pull`. 7.3.0 uses the same game data as 7.2.0.
7. Start the server, log in with a 7.3.0 client and check that your account is there.

**Going back.** Keep the backup until 7.3.0 runs well. To go back, stop the server, put the
backup folder back and restore the database with
`mongorestore --drop --db grasscutter backup-7.2.0/grasscutter`.

**Android download mirror.** If your server hands out the Android game data, fill the mirror for
7.3.0 with `mirror.py` (see [Android download mirror](#android-download-mirror)). The new files go
into new folders next to the 7.2 ones, and `mirrorPath` stays the same. The 7.2 folders can be
deleted once no 7.2.0 phone is left.

**For the players**

- **PC:** a 7.3.0 game and the patch for it.
  [GCLauncher](https://github.com/propanisen/GCLauncher) reads the game version and downloads the
  matching patch by itself. The last patch for 7.2.0 is v0.3.0 of
  [hk4e-patch-universal](https://github.com/propanisen/hk4e-patch-universal); 7.3.0 needs a newer
  one.
- **Android:** build the app again from the 7.3.0 XAPK, see
  [Grasscutter-Android](https://github.com/propanisen/Grasscutter-Android).

## Commands

In-game commands start with `/`; in the server console the `/` is left out. `help` lists commands,
`help <command> [subcommand...]` shows syntax and aliases. The console supports Tab completion and
shows the matching syntax for invalid arguments.

`cards auto on` lets the server play your cards in the card game until you log out, `cards auto off`
gives them back. With the permission `player.cards.give`, `cards give all` (or the number of a
card) adds cards to a collection and `cards exp <amount>` adds experience.

Player selectors: `@UID`, `username@`, or `username@UID`. Account management is console-only.

Players without permissions can use `/gm`. The server's chat message at every login
(`joinOptions.welcomeMessage`) and the first welcome mail point to `/gm help`.

| Command | What it does |
| --- | --- |
| `/gm help` | Lists what a player can do on this server: the `/gm` commands and every other command their account may use. |
| `/gm oculus status` | Oculi collected and left, per region. |
| `/gm oculus offer` | Offers your oculi to the statue of this region, if its menu shows no offering. |
| `/gm oculus collect <region\|all>` | Collects every oculus of a region into the bag (regions below). |
| `editor download` | Loads the package for the level editor from the official address, so that the players get it from your server. `editor` shows whether it is there. Permission `server.editor`. |
| `/gm wonderland` | Goes into the Miliastra Wonderland hall, or back to Teyvat from a hall (also `/gm hall`). Needs a Wonderland figure. |

Regions: `mondstadt`, `liyue`, `dragonspine`, `inazuma`, `chasm`, `sumeru`, `fontaine`, `natlan`,
`nodkrai`, `snezhnaya`, `other` and `all`. Collected oculi do not come back. Offering them gives the
statue's level, rewards, quest step and achievements, as its menu does.

The oculi come from the scene scripts in the resource pack; regions whose oculi are missing there
(Sumeru has only 2) cannot be collected in full. An admin can run it for another player with the
`player.gm.others` permission, e.g. `gm oculus collect all @10001` in the console.

```text
help teleport pos
give 202 --amount 3 @10001
```

### Log

The server writes to the console and to `logs/latest.log`. Info, warnings and errors are always
written; the `log` command switches the rest while the server runs:

| Command | What it does |
| --- | --- |
| `log` | Shows the current mode and areas. |
| `log normal` | Short log (default). Also turns packets and single areas off. |
| `log dev` | All development messages, with details of skipped errors. |
| `log <area> on\|off` | One area only: `quest`, `coop`, `teapot`, `combat`, `dungeon`, `world`, `scripts`, `items`, `battlepass`, `login`, `database` or `packets`. |
| `log hidden` | Lists errors the server skipped to carry on, with place, number and last error. `log hidden clear` empties the list. |

`log packets on` writes every network packet with its content, which can be hundreds of MB per hour;
`proto` has the finer settings. When you report a bug, the output of `log hidden` helps.

After a restart the values from `config.json` apply:

```json
"logging": { "mode": "normal", "areas": [] }
```

It is part of `server`. A new file starts every day or at 100 MB; old files are compressed and stay
below 1 GB together.

See the [CLI guide](dev/cli-picocli-migration.md) and the
[command API v5 guide](dev/plugin-command-api-v5.md) for plugins.
