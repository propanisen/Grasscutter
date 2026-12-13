# What works and what does not

The state of each part of the game on this server with the 7.2.0 client. It is updated with
every fix. For the story and quests, see [story.md](story.md).

| Mark | Meaning |
| --- | --- |
| ✅ | Works, played in the game. |
| 🟡 | Works in part. The notes say what is missing. |
| ❌ | Does not work. |
| ❔ | Not tested in the game yet. The code may be there. |

Only what was really checked gets ✅ or ❌. If you test something marked ❔, please open an issue
with what you saw.

Last updated: 2026-12-13 (v7.2.0-29).

## Account and menus

| Part | State | Notes |
| --- | --- | --- |
| Login, logging in again | ✅ | Fixed in v7.2.0-1: logging in a second time failed on saved quest data. |
| Account page `/account` (create an account, change the password) | 🟡 | Added in v7.2.0-24. On Android, "Register now" and "Forgot password" in the login window open it (tested 2026-12-09). Creating an account with it was not tried yet. On PC, with GCLauncher 0.5.1 or newer, both links open the account page in the game's built-in browser, and the launcher cleans up after the game (tested 2026-12-10). Before GCLauncher 0.7.0 this only worked from the second launch on a new Wine prefix; 0.7.0 creates the prefix before the first launch (tested with a new prefix outside the game, not yet in the game). With another launcher they open HoYoverse's pages. The page is in 15 languages since v7.2.0-25 (texts checked by tests, the translations not by native speakers). |
| Mail | ✅ | Fixed in v7.2.0-4: the mailbox kept "receiving mail". Every release sends its notes as a mail. |
| Announcements board | ❌ | Does not load with the 7.2 client. Release notes come by mail instead. Hide the icon with ID 4, see [setup.md](setup.md#hiding-paimon-menu-icons). |
| Paimon menu icons | ✅ | Any icon in the list can be hidden through `config.json`, see [setup.md](setup.md#hiding-paimon-menu-icons). |
| Feedback and community buttons | ✅ | Open this server's `/feedback` page and the GitHub project instead of the official pages. |
| Reviving after death | ✅ | Fixed in v7.2.0-3: pressing OK on the revive notice did nothing. |
| Welcome mails | ✅ | A new account gets 1,000,000 Primogems and 10,000,000 Mora, and in a second mail 100,000 Genesis Crystals for the outfit shop. |
| Birthday letters | ❔ | Added in v7.2.0-6. |

## Android

| Part | State | Notes |
| --- | --- | --- |
| Login with the Android 7.2 app | ✅ | Tested 2026-12-08. The app is built with [Grasscutter-Android](https://github.com/propanisen/Grasscutter-Android). |
| Game download from the server's mirror | ✅ | Tested 2026-12-08: the whole download (about 54 GB with one voice language) comes from the server, about 100 MB/s on the LAN. One silence data file is the older APK version, see [tools/android-mirror-7.2.0](../tools/android-mirror-7.2.0/README.md). |
| Playing on Android | ✅ | Tested 2026-12-08: into the game after the download. Single parts of the game are listed in the sections below. |

## Story and quests

| Part | State | Notes |
| --- | --- | --- |
| Archon Quests up to Sumeru Act V | 🟡 | The server-side story walk gets through. In the game, the Prologue (Mondstadt, Acts I to III) is played to the end. See [story.md](story.md). |
| Acts after Sumeru Act V | 🟡 | Started by public unlock rules ([archon_act_starts.json](../src/main/resources/quests/archon_act_starts.json)). The story walk gets through *Caribert*, *Inversion of Genesis*, all of Fontaine and Natlan, and Nod-Krai up to Act V; it stops in Nod-Krai Act VI at a quest variable the client sets. Snezhnaya Acts I to IV run through as well. In the game, *Caribert* starts but stopped at a sphere whose scene script is missing. Steps like that are now skipped (see the next row); not tested in the game yet. |
| Quests in scenes without scripts | 🟡 | The server scene scripts of newer content are missing from all resource packs (they never ship with the client). 1114 Archon Quest steps in 106 main quests, 684 Story Quest steps and 1826 world quest steps cannot work. Archon Quests, Story Quests and world quests that matter skip such steps with a chat message; 345 world quests that matter to nothing else are not offered. Numbers and rules in [story.md](story.md#missing-scene-scripts), every step with id and reason in [unplayable-quests.md](unplayable-quests.md). Tested in the game through *Caribert* (2026-12-11): steps are skipped with a chat message. |
| Story Quests | 🟡 | The story walk gets through Amber, Razor, Yoimiya and Ayaka. Amber's flight exam works in the game since the swept region check. |
| World quests | 🟡 | Many steps get their lost start conditions and actions back from older data. "Kaeya's Problem" and "Secret Pirate Treasure" were fixed after playing. |
| Commissions | ❔ | |
| Events | ❔ | |

## World and exploration

| Part | State | Notes |
| --- | --- | --- |
| Teleport Waypoints, Statues of The Seven | ✅ | |
| Chests | ✅ | |
| Viewpoints | ✅ | Fixed after v7.2.0-18: the server ignored them. They now go into the archive and disappear once seen. |
| Gliding challenges with rings | ✅ | Fixed in v7.2.0-18: fast gliding skipped checkpoints. |
| Oculi | 🟡 | `/gm oculus collect mondstadt` played in the game: the oculi are gone from the map. After v7.2.0-20: collected oculi from the later regions could come back when their group loaded again, and each one counted 8 times with the reward multiplier. `/gm oculus collect <region\|all>` collects a whole region. Offering at the Mondstadt statue up to level 10 played in the game. If a statue's menu shows no offering (only healing), `/gm oculus offer` offers them instead; whether the map's oculus counter follows is not tested yet. |
| Door of the Knights of Favonius headquarters | ❔ | Showed no way in, probably because the quest that opens it was not reached yet. Not checked again. |
| Map fog, the Chasm underground map | ❔ | Fixed in AstaPS, taken over in v7.2.0-15. |
| Phlogiston in Natlan | ❔ | Added in v7.2.0-15. |

## Progression

| Part | State | Notes |
| --- | --- | --- |
| Adventure Rank, World Level | 🟡 | Enemy levels follow the World Level as in the game (World Level 2: level 34). After v7.2.0-21 the World Level waits for the Ascension Quests at rank 25, 35, 45, 50 and 58; whether those domain trials can be played is not tested yet. |
| Lowering the World Level in the menu | ❌ | The 7.2 number of that request is unknown. An admin can set it with `setprop wl <n> @<uid>`. |
| Achievements | 🟡 | Since after v7.2.0-18 the server grants finished quests, revealed regions, waypoints and opened chests; quest, region and waypoint ones catch up on login. After v7.2.0-21: the oculus achievements at Statue of The Seven level 10, played in the game for Mondstadt. Achievements the client reports itself (watchers) and many other types are not checked yet. |
| Reward multiplier | ✅ | `rates.rewards` in `config.json`, see [setup.md](setup.md#rewards). |
| Adventurer Handbook | ❔ | |
| City reputation | ❌ | Not implemented: no levels, requests or bounties. Talking to Hertha in Mondstadt sent a request the server did not know (26100 in 7.2). An empty answer opened a blank page that could not be closed; the server now answers that the reputation is not open yet: the page no longer opens (tested 2026-12-12), and a chat message says why. The 7.2 fields of the reputation data are obfuscated, so a real implementation would mean guessing. |
| Offerings | ❔ | |

## Shop and wishes

| Part | State | Notes |
| --- | --- | --- |
| Battle Pass | ❌ | The season, level and points show, but the reward track stays empty and no button in the window reacts; only closing the game gets out. All its packets match the 7.2 client protocol, and the client sends nothing after marking the pass as viewed, so it breaks on a value the server does not know yet. Hidden by default through its menu icon (ID 3) or `battlePassEnabled: false`. |
| Wishes | ✅ | Weekly banner rotation (`bannerRotation`) added after v7.2.0-20, not tested in the game yet. |
| Shops | ✅ | Paying with real money does not work; Genesis Crystals come by welcome mail instead. |

## Activities

| Part | State | Notes |
| --- | --- | --- |
| Miliastra Wonderland | 🟡 | The lobby, costumes and items work. Popular Wonderlands, creating levels, tasks and rewards do not. The shop is not tested. Its buttons cannot be hidden. |
| Domains | 🟡 | 1220 of 2050 domain scenes have no scene scripts and cannot be entered; the chat says why (tested 2026-12-11 with an Artifact domain and the *Caribert* domain). Trounce domains all have scripts; of the Artifact, Talent and Weapon domains 12 cannot be entered, 52 run on a built-in stand-in. Numbers in [story.md](story.md#missing-scene-scripts). Playing the domains that have scripts is not tested yet. |
| Ley Line Outcrops | ❔ | Claiming with Condensed Resin was fixed in AstaPS (v7.2.0-15). |
| Stygian Onslaught | ❔ | Taken over from AstaPS in v7.2.0-15. |
| Serenitea Pot | ❔ | Leaving, saving furniture and the first layout were fixed in AstaPS (v7.2.0-15). |
| Spiral Abyss | 🟡 | Floors 1-8 are played once, floors 9-12 reset on the 16th of each month. Tested on 2026-12-13: floor 1 open, floors 2-8 locked, countdown shown, floor 1 chamber 1 cleared. Later chambers, floors 9-12 and the monthly reset are not yet tested. |
| Imaginarium Theater | ❔ | |
| Fishing, cooking, crafting, forging | ❔ | |

## Multiplayer

| Part | State | Notes |
| --- | --- | --- |
| Co-Op Mode, friends, chat | ❔ | Commands in the chat work (`/` or `!` in front). `/gm help` lists what a player can do. |
