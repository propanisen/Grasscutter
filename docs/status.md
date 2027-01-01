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

Last updated: 2026-12-27.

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
| 🟡 | Cold and weather | Warmth and frost in Snezhnaya, Sheer Cold on Dragonspine and in its domain work. The weather follows the place from Mondstadt to Sumeru; the data has no outlines for the later regions. Being wet speeds the cold up; snowstorms do not yet, and Snezhnaya only has light snow. |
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
| 🟡 | City reputation | Levels, the rewards for quests and levels, the residents' requests, bounties and exploration work in Mondstadt; the other cities use the same code and are not tested. The exploration percentage also counts up in Fontaine, Natlan and Nod-Krai; there it is calculated and can differ from the original. Bounty clues hidden in plants are left out. The discount of the merchants is tested in Mondstadt. |
| 🟡 | Reputation: tribes of Natlan, Nod-Krai, Snezhnaya | Tribes: levels, quests, bounties, deliveries, exploration rewards and level rewards work; levels and level rewards tested with all six tribes, the rest with two. Selenic Chronicles and Secret Tsarist Assignment: one quest a week, the rewards of part I arrive; most of the later quests are not played yet. The change of the week is tested, with quests, bounties and deliveries. Snezhnaya has no exploration progress yet. |
| ❔ | Adventurer Handbook | The domain list works, the rest is not tested. |
| ❔ | Offerings | |

## Shop and wishes

| | Part | Notes |
| --- | --- | --- |
| ✅ | Wishes | Tested in the game on 7.3: the Chronicle banner (choosing, cancelling the course, animation, skipping), buying Fates in the wish screen, and the weekly rotation with the Chronicle banner as an extra tab. |
| 🟡 | Top-up and gift shop | Tested in the game: crystals, the Blessing of the Welkin Moon and a glider. The other items use the same purchase; what the toys do was not tried. Android shows no crystal packs. |
| ✅ | Shops | No real money: everything costs Mora or currencies of the game. With 7.3 every purchase was blocked by "maximum Masterless Stella Fortuna reached"; fixed and tested. |
| 🟡 | Battle Pass | See below. |

**Battle Pass:**
- All free and paid rewards up to level 50 can be claimed, also at once and with the chests to choose
  from. Levels can be bought by command.
- Tasks count, and their points and items can be claimed. Original Resin counts with `resinUsage` off
  too. Only tested outside the game: the tasks for the theater, the tavern guests and the salesman in
  a friend's teapot.
- A season lasts six weeks, then the pass starts over by itself (not yet seen in the game).
- A reward plan can be chosen when the pass is unlocked. The game asks once per season.
- The "unlock" button is hidden when the pass is paid (PC only; on phones it stays visible).
- Tasks for bounties count, not tested in the game yet. No progress for limited-time events.

## Activities

| | Part | Notes |
| --- | --- | --- |
| ✅ | Cooking | |
| 🟡 | Domains | See below. |
| 🟡 | Spiral Abyss | Floor 1, chamber 1 and floor 2, chamber 1 cleared. The rest is not tested yet. |
| 🟡 | Miliastra Wonderland | See below. |
| ✅ | Ley Line Outcrops | Both kinds give their rewards. Resin is only taken with `resinUsage` on. |
| ❔ | Stygian Onslaught | |
| ✅ | Serenitea Pot | Played on 7.3: entering and leaving (over the map), building and saving outside and in the main house, companions with their Companionship EXP, Realm Currency, the Realm Depot, making and cancelling furnishings, the Trust Rank rewards up to rank 10, and changing the realm to Natlan and Nod-Krai, with building and saving there too. Gardening works: sowing, sprouts, ripe plants and harvesting. Paimon can be placed as a companion and talks. The travelling salesman sells his goods. The music of the main house can be changed, stays after leaving, and more songs can be unlocked. Not tested yet: clearing a bed, the music outside, visits by friends. |
| 🟡 | Hangout Events | All 19 chapters are built in. A server-side test reaches all 102 endings; in the game only the start of Kaeya's chapter is tested. After giving up in the middle, story variables from earlier talks are not sent back to the game. |
| 🟡 | Card game (Genius Invokation TCG) | Tested in the game: Diona's four lessons, duels against opponents in the world, a tavern challenge, building and sharing decks, the TCG Player's Manual, the weekly guests in the Cat's Tail, Proficiency and Dynamic Skins, the card shop, invitation duels with Diona, Kaeya and Sucrose, the duel in a world quest, and autoplay. Outside the game, all 137 duels with special rules ran through and every action card was played once without an error; not every effect is compared with its text. Not tested yet: the regulars, most of the special rules in the game. Duels between players and the Arena of Champions are untested; nothing has been built for them yet. Duels are tested on Android too. |
| 🟡 | Imaginarium Theater | All seasons from July 2024 to December 2026 are built in. Played with enemies defeated by command: July 2024 completely in the hard mode, acts 4 to 10 of December 2026 in the Lunar mode, a lost act, and a fight with a friend's guest character. The other seasons are not played. Missing: support from the audience, wish list and exchange of Lunar Arcana cards. The explanation of the extra challenges comes up every time. |
| 🟡 | Fishing, crafting, forging | Crafting at the benches in Liyue Harbor and Mondstadt is tested in the game with v7.3.0-5. Forging was tested on 7.3. Fishing works: the world quest "Exploding Population" is played to its end on 7.3, with casting, the bite, the pull and the catch at both of its spots. The ordinary spots at Cider Lake and Luhua Pool work too; the game switches to the Traveler for it and back. The data has no spots from Fontaine on. Not tested yet: the other ordinary spots, most baits, the fish that return after a while. |

**Miliastra Wonderland (7.3):**
- Works in the game: making the Wonderland figure, the hall and the way back to Teyvat, the hall menu
  with the people in it, the Miliastra merchant, and the outfit screen with trying on, buying and up
  to 50 outfit plans.
- Wishes: the 20 event wishes and the standard wish, single and ten at once, with the published
  chances, copies that become shards or materials, choosing the next outfit catalogue, and making
  outfits from catalogues. Not tested in the game yet: whether the chosen catalogue really comes next,
  and making single parts.
- The Wonderland figures fight in Teyvat: normal attacks, Elemental Skill and Burst in all seven
  elements, and changing the weapon (tested with Manekina).
- Own halls: name, description, password (also a wrong one) and invitations, tested with two players.
- Playing Wonderlands from the list, with a finish, a time and a reward. They are files on the server:
  [Build and share Wonderlands](wonderlands.md). The ones on the official servers cannot be loaded.
- "My Miliastra Wonderland" opens the level editor of the game: building, saving, the test play,
  uploading, taking back, and playing an uploaded level from the list. The test play needs the
  Miliastra Sandbox on the PC, see [The level editor](level-editor.md). Deleting an uploaded
  level is not tested. Uploaded levels are not reviewed, they are there at once.
- Node graphs of the editor: this server runs about 300 of the 503 node kinds. Played in the game:
  a quiz and an obstacle run from start to end (tabs, custom variables, a text box, a timer, the end
  of a game, moving, turning and vanishing platforms, things to collect, checkpoints), signals,
  creatures, start points, and objects that move, turn or follow a path. Built but not tested in the
  game: global timers, the time of day (a level set to evening stayed bright), switching layouts, health and reviving, the inventory, classes, deployment
  groups, unit status, effects and sounds. Missing are among others fights and skills of the figure,
  shops, cameras and vehicles; the log names each node that a level uses and the server does not know.
- At the end of a level from the editor the game shows whether it is won or lost, and players come
  back to the hall by themselves. The table with the results is missing.
- Not tested: playing together in one Wonderland. Missing: wishing for friends.
- The way into the hall is `/gm wonderland`.

**Domains:**
- Dvalin's weekly boss domain works, with both phases and the reward.
- 1220 of 2050 domain scenes have no scene scripts and cannot be entered; the chat says why.
- Of the 300 Artifact, Talent and Weapon levels, 124 are not playable: 28 cannot be entered, 96
  open but have no starter key.
- The one-time domains give the reward for their first completion. They can be played again without
  another reward; a chest that was opened stays away.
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
