# What works and what does not

The state of each part of the game on this server with the 7.3.0 client. For the story and
quests, see [story.md](story.md). What changed when is in the [changelog](../CHANGELOG.md).

| Mark | Meaning |
| --- | --- |
| ✅ | Works, played in the game. |
| 🟡 | Works in part. The notes say what is missing. |
| ❌ | Does not work. |
| ❔ | Not tested in the game yet. The code may be there. |

Only what was really checked gets ✅ or ❌. If you test something marked ❔, please open an issue
with what you saw.

Last updated: 2026-12-26.

## Account and menus

| | Part | Notes |
| --- | --- | --- |
| ✅ | Login, logging in again | |
| ✅ | Mail, welcome mails | Every release sends a short mail with its highlights. |
| ✅ | Paimon menu icons | [Icons can be hidden.](setup.md#hiding-paimon-menu-icons) |
| ✅ | Feedback and community buttons | Open this server's own pages. |
| ✅ | Reviving after death | |
| 🟡 | Account page `/account` | See below. |
| ✅ | Announcements board | Shows the notes of the last releases (tested in the game with mouse and controller). |
| ❔ | Birthday letters | |

**Account page:**
- "Register now" and "Forgot password" in the login window open it on Android, and on PC with
  GCLauncher 0.5.1 or newer. With another launcher they open HoYoverse's pages.
- Creating an account with it was not tried yet.
- It is in 15 languages; native speakers have not checked the translations.

## Android

| | Part | Notes |
| --- | --- | --- |
| ✅ | Login | With the app from [Grasscutter-Android](https://github.com/propanisen/Grasscutter-Android); tested with 7.3.0 on 2026-12-17. |
| ✅ | Game download from the server | About 81 GB for 7.3.0 with all voice languages, see [Android download mirror](setup.md#android-download-mirror). |
| ✅ | Playing | |

## Story and quests

| | Part | Notes |
| --- | --- | --- |
| 🟡 | Archon Quests | The Mondstadt Prologue and Liyue Acts I to III are played to the end. On the server-side story walk, Nod-Krai Acts VI to X and Snezhnaya up to Act VIII (7.3) are complete; not yet tested in the game beyond the start of Nod-Krai Act VI. |
| 🟡 | Story Quests | Several finished, see [story.md](story.md#played-in-the-game). All 49 with a Story Key can be opened from the quest menu once their rank and quests are met; a server-side test plays each to its last step. In the game the menu, the first part of Klee's and Xiangling's are tested. Newer ones (from about game 4.0) may show no goal at some steps. |
| 🟡 | Tribal Chronicles | All 18 acts start and can be finished in a server-side test. In the game one act is played from start to finish, and the next one started by itself; the others are not played yet. |
| 🟡 | World quests | Some finished; 149 broken ones are not offered. |
| 🟡 | Quests without scene scripts | The broken steps are skipped, with a chat message. |
| 🟡 | Challenges made of parts | Lua `CreateFatherChallenge`, `AttachChildChallenge` and `StartFatherChallenge` (134 scripts) work for parts that guard a gadget, survive, kill monsters or trigger in time. Tested in the game in *Turning Point* (Liyue Act III). Parts of other kinds, such as counting triggers, never decide: such a challenge fails when its time runs out. |
| 🟡 | Stuck quests | `/quest skip` (operators) and `/gm quest skip` (players) finish the current step the regular way, as an emergency fallback only. Not yet tested in the game. |
| ❔ | Commissions | |
| ❔ | Events | |

## World and exploration

| | Part | Notes |
| --- | --- | --- |
| ✅ | Teleport Waypoints, Statues of The Seven | |
| ✅ | Chests | Also under water and in the newer regions. |
| 🟡 | Cold and weather | Warmth and frost in Snezhnaya, Sheer Cold on Dragonspine and in its domain work. The weather follows the place from Mondstadt to Sumeru; the data has no outlines for the later regions. Snowstorms and being wet do not speed the cold up yet. |
| ✅ | Viewpoints | |
| ✅ | Gliding challenges with rings | |
| ✅ | Knights of Favonius headquarters | Can be entered; maybe not yet early in the story. |
| 🟡 | Oculi | Collecting and offering work in Mondstadt. |
| 🟡 | World puzzles | Liyue crane statues (Jueyun Karst) work, with their light beams; 44 more device kinds not yet tested. |
| ❔ | Open-world groups from Open-Shen-Resources | About 6,900, see the [changelog](../CHANGELOG.md). |
| ❔ | Map fog, the Chasm underground map | |
| ❔ | Phlogiston in Natlan | |

**Oculi:** if a statue shows no offering, use `/gm oculus offer`. Whether the oculus counter on
the map follows is not tested yet.

## Progression

| | Part | Notes |
| --- | --- | --- |
| ✅ | Lowering the World Level in the menu | There is no waiting time. |
| ✅ | Reward multiplier | `rates.rewards`, see [setup.md](setup.md#rewards). |
| 🟡 | Adventure Rank, World Level | Ascension Quests up to Adventure Rank 55 finished in the game; the one at Adventure Rank 58 is not tested yet. |
| 🟡 | Achievements | Quests, regions, waypoints, chests and oculi; other kinds not checked. Ley Line blossoms and the Mondstadt/Liyue chest counts are fixed but not yet tested. |
| ✅ | Characters above level 90 | Raised to 95 and 100 in the menu. A 5-star character drawn again at C6 brings one Masterless Stella Fortuna, the material for it (tested in the game). |
| ❌ | City reputation | No levels, requests or bounties. The chat says so. |
| ❔ | Adventurer Handbook | The domain list works, the rest is not tested. |
| ❔ | Offerings | |

## Shop and wishes

| | Part | Notes |
| --- | --- | --- |
| ✅ | Wishes | Tested in the game on 7.3: the Chronicle banner (choosing, cancelling the course, animation, skipping), buying Fates in the wish screen, and the weekly rotation with the Chronicle banner as an extra tab. |
| ✅ | Shops | No real money; Genesis Crystals come by welcome mail. With 7.3 every purchase was blocked by "maximum Masterless Stella Fortuna reached"; fixed and tested. |
| 🟡 | Battle Pass | See below. |

**Battle Pass:**
- Free and paid rewards can be claimed. Levels can be bought by command.
- The daily login mission counts and gives its points.
- A season lasts six weeks, then the pass starts over by itself (not yet seen in the game).
- A reward plan can be chosen when the pass is unlocked. The game asks once per season.
- Known bug: the "unlock" button stays visible although the pass is unlocked.
- No progress yet for missions about weekly bosses, Ley Line blossoms, furniture, Realm
  Currency, reputation, bounties and most season events.

## Activities

| | Part | Notes |
| --- | --- | --- |
| ✅ | Cooking | |
| 🟡 | Domains | See below. |
| 🟡 | Spiral Abyss | Floor 1, chamber 1 cleared. The rest is not tested yet. |
| 🟡 | Miliastra Wonderland | See below. |
| ✅ | Ley Line Outcrops | Both kinds give their rewards. Resin is only taken with `resinUsage` on. |
| ❔ | Stygian Onslaught | |
| ✅ | Serenitea Pot | Played on 7.3: entering and leaving (over the map), building and saving outside and in the main house, companions with their Companionship EXP, Realm Currency, the Realm Depot, making and cancelling furnishings, Trust Rank up to 4 with its rewards, and changing the realm to Natlan and Nod-Krai, with building and saving there too. Not tested yet: music, visits by friends, the travelling salesman. Not working yet: Paimon as a companion, gardening. |
| 🟡 | Hangout Events | All 19 chapters are built in. A server-side test reaches all 102 endings; in the game only the start of Kaeya's chapter is tested. After giving up in the middle, story variables from earlier talks are not sent back to the game. |
| ❔ | Imaginarium Theater | |
| 🟡 | Fishing, crafting, forging | Crafting at the benches in Liyue Harbor and Mondstadt is tested in the game with v7.3.0-5. Forging was tested on 7.3. Fishing works: the world quest "Exploding Population" is played to its end on 7.3, with casting, the bite, the pull and the catch at both of its spots. The ordinary spot at Cider Lake works too, up to the catch. Not tested yet: the other ordinary spots, other baits, the fish that return after a while. |

**Miliastra Wonderland (7.3):**
- Works in the game: making the Wonderland figure (it stays after a new login), the hall with
  the figure, the Wonderland level in the profile, the Miliastra merchant with its tabs and
  goods. Bought goods show "maximum quantity" and cannot be bought twice.
- Goods are paid with Primogems for now. The Wonderland currencies (1,000,000 each, given once
  per account) are held by the server but not shown by the game yet.
- The game goes into the hall by itself only right after the figure is made. After that, use
  `/gm wonderland` (and again to go back to Teyvat; not yet tested in the game).
- Known bugs: the outfit screen (Look-Kombi) shows "no clothing" and cannot be left; a new
  login gets out of it. "Popular Wonderlands" says the data could not be loaded. Bought bundles are not
  unpacked. No levels, editor, tasks or rewards.

**Domains:**
- Dvalin's weekly boss domain works, with both phases and the reward.
- 1220 of 2050 domain scenes have no scene scripts and cannot be entered; the chat says why.
- Of the 300 Artifact, Talent and Weapon levels, 124 are not playable: 28 cannot be entered, 96
  open but have no starter key.
- Domains opened by a puzzle work. Most others with scripts are not tested yet.
- When the whole team falls in a domain, the death screen shows the revives left, and Revive,
  Restart and Leave work (tested 2026-12-20).
- The domain in scene 1024 (dungeon 24) gives its reward and then leaves on its own after the
  countdown, as in the official game (tested 2026-12-20).
- The numbers are explained in
  [dev/quest-data-gaps.md](dev/quest-data-gaps.md#missing-scene-scripts).

## Multiplayer

| | Part | Notes |
| --- | --- | --- |
| ✅ | Co-Op Mode, friends | See below. |
| ❔ | Chat | Commands work (`/` or `!` in front). `/gm help` lists them. |

**Co-Op Mode** (PC and Android together):
- Joining a friend's world and walking around together works.
- Domains together work through "Co-Op" at the domain entrance: two players who search for the
  same domain are matched, confirm, and enter it together (tested 2026-12-20).
- Inviting friends from your world into a domain team works ("Co-Op Challenge" at the domain
  entrance): invite, accept, change characters, get ready. The host waits until everyone has
  answered and is ready; then all enter together. Finishing the domain, claiming the reward
  and leaving work; when the host leaves, the others are taken out after the countdown
  (tested 2026-12-21).
- Puzzles for two players work, for example the heart-shaped chest on the island near Yaoguang
  Shoal (tested 2026-12-20).
- "Back to my world" for the guest and "Disband" for the host work (tested 2026-12-20 and
  2026-12-21).
- When a player closes the game instead, their character stays in the other world for about 15
  seconds, until the server notices the lost connection (the game sends no logout message; tested
  2026-12-21).
- Friend requests to an offline player now come with the friend list (fixed, not yet tested).
- Once, the first Android login right after a server restart dropped; the next one worked.
