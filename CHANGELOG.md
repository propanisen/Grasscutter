# Changelog

Changes per release of Grasscutter. Release tags are `v<game version>-N`, for example
`v7.3.0-1`, where `N` counts releases for that game version. Changes waiting for the next release
are listed under **Unreleased**.

The list starts with v7.3.0-13, together with v7.2.0-31.3, the last release for game version 7.2.0.

## Unreleased

### Added
- **Banner rotation:** `hours` sets the length of a phase in hours, alone or on top of `weeks`, for
  example 84 for three and a half days. See [setup.md](docs/setup.md#wish-banners). Added by @snidlin in [#9](https://github.com/propanisen/Grasscutter/pull/9).
- **Spiral Abyss:** `tower.resetUnit`, `resetInterval` and `resetStart` set how often the Abyss resets,
  in months, weeks or hours. Without them nothing changes. See
  [setup.md](docs/setup.md#spiral-abyss-reset). Added by @snidlin in
  [#10](https://github.com/propanisen/Grasscutter/pull/10).
- **Updating:** the server adds every option your `config.json` does not have yet at the first start,
  also those of earlier releases. They change nothing until you edit them. Your own settings stay, and
  the file before is kept as `config.json.old`.

### Fixed
- **Quest domains of 7.3:** the frog bombs of the training in quest 7036 never went off, so the
  training could not be finished. Needs the current resource pack.
- **Quest domains of 7.3:** when the quest goes on outside, you are brought out after a few seconds
  (not tested in the game yet).
- **Crystals and Blessing for Mora:** the window after a purchase opened twice, could not be closed
  with a controller, and did not open any more after the first purchase.
- **Archon Quests:** many scenes of the newer chapters play now instead of being skipped. Steps that
  ask for a fight or a device end when you have done that, no longer when you get there. Needs the
  current resource pack.
- **Archon Quests:** 24 steps that cannot be finished yet are skipped, 10 of them in Irminsul
  (quest 6036). Needs the current resource pack.
- **Archon Quests of 7.x:** the copy of the world that several chapters are set in could not be
  entered (dungeon 1345 and three more). Needs the current resource pack.
- **Quests:** a step that ends at its marker ends there again when you play it a second time.
- **Legend Quests:** the Mountain King attacked before his step had started. Two more fights ended
  as soon as you got there, now you have to win them. Needs the current resource pack.
- **World Quests:** eleven fights, most of them against the Fatui, ended as soon as you got there. The
  enemies come with the step now and have to be beaten. Needs the current resource pack.
- **Enemies:** a whole group of enemies sometimes did not appear, mostly shortly after the server
  started. A fight of a quest could not be won then.
- **Snezhnaya:** near Old Kitezhgrad the whole view turned black after a few seconds and stayed black
  in other regions too. Needs the current resource pack.
- **First server start:** two red error lines are gone that were no real errors. Thai server texts are
  loaded now, their file comes in two parts.
- **Console:** `account create` without a UID said "UID 0". It now says that the account gets its UID
  at the first login.
- **Domains:** 20 doors led back to Mondstadt, most of them of quests of 7.3. You are in front of the
  door again now (not tested in the game yet).

## v7.3.0-18 (2027-01-01)

### Added
- **Wonderland figures fight in Teyvat:** Manekin and Manekina have their Elemental Skill and Burst
  in all seven elements and can change weapons. They follow the element of the Traveler.
- **New Wonderland "Starfall Run":** an obstacle run over floating islands with twelve stars, moving
  plates and three checkpoints. Needs the current resource pack.
- **Genesis Crystals for Mora:** "Crystal Top-Up" sells all six packs with one click (PC only).
- **Blessing of the Welkin Moon for Mora:** 10,000 Mora for 30 days, in the recommended goods (PC
  only) and in the gift shop. `blessingDailyPrimogems` sets the Primogems per day.
- **Gift shop:** about 140 rare items of past events for 1,000 Primogems each: gliders, weapon looks,
  instruments, name cards and small companions. What you own is no longer listed. Needs the current
  resource pack. See [setup.md](docs/setup.md#gift-shop-and-crystals).
- **Server time zone:** `serverTimeZone`, for example `UTC+1` for Europe. Commissions, shops,
  bosses, the Spiral Abyss, theater, card game, fishing and teapot now all change at 4:00 there.
  Some of them followed the clock of the computer before. See [setup.md](docs/setup.md).
- **City reputation, bounties:** three offers per city, three finished ones per week in all cities
  together, from reputation level 2. Find the clues with Elemental Sight, then defeat the target
  within ten minutes. Tested in Mondstadt; Liyue, Inazuma, Sumeru and Fontaine are not tested yet.
- **City reputation, exploration:** the exploration progress of a city counts, and its rewards can be
  claimed. The map shows the progress per area, up to Nod-Krai. The scene scripts name the points of
  each chest and oculus up to Sumeru; for Fontaine, Natlan and Nod-Krai they are calculated from the
  chests and oculi in the resource pack, so the percentage can differ from the original. Needs the
  current resource pack. The rewards are tested in Mondstadt, the percentage on the map in Mondstadt,
  Fontaine, Natlan and Nod-Krai.
- **Tribes of Natlan:** each tribe has its own bounties, deliveries of goods and exploration
  rewards, next to its quests and levels. Levels and level rewards are tested with all six tribes, the rest
  and the change of the week with two.
- **Reputation in Nod-Krai and Snezhnaya:** the Selenic Chronicles and the Secret Tsarist Assignment
  open one quest a week and pay their rewards. The first quests and the change of the week are
  tested in the game, most of the later quests are not.
- **Merchants' discount:** general goods and souvenirs cost 10 % less with enough reputation. Tested
  in Mondstadt, not yet in Natlan, Nod-Krai and Snezhnaya.
- **New world quests in Snezhnaya:** "Looming Shadows" goes on after "A Special Selection", parts I to
  VI (only the start of part I tested). Needs the current resource pack.
- **Archive:** shows how often an enemy was defeated. Every variant of an enemy counts for its entry;
  most did not before. Hunted animals, and picked up critters and landed fish (these two not tested
  in the game yet), are added to the archive too.
- **Devices that take an item or offer a talk** answer now, for the scripts that use them (not tested
  in the game yet).

### Fixed
- **Login:** "The game has been updated. Please log in again" came at every login on servers without
  the optional Windows hotfix data, with new and existing accounts. Broken since v7.3.0-17.
- **Quest domains of 7.3:** both trainings (quests 7036 and 77262) can be played to their end. In the
  second one the shots to dodge are missing, it ends after 30 seconds. Needs the current resource
  pack.
- **Archon Quest in the cathedral of Mondstadt (the Holy Lyre):** both Travelers can throw stones again
  to distract the guards, and after a new login you are back in front of the room instead of stuck in
  it. Fixed by @snidlin in #5.
- **Abilities of 7.3:** the abilities of objects, monsters and characters are those of the released
  game version; part of them was older or missing. Needs the current resource pack.
- **Domains:** Fane of Panjvahe, Somalata Inland Sea and Purification Spring can be completed; all
  36 one-time domains now have their challenge. Needs the current resource pack.
- **Domains:** the device that starts the challenge is back on the next visit. It stayed away
  forever in more than 20 domains.
- **King Deshret's mechanisms:** the clearance rises with the desert quests. It always stayed at 0.
- **Quests:** 755 steps in the quest log waited for a script that does not exist, and the quest stood
  still. They now go on when you reach the marker; enemies that belong to the step have to be
  defeated first (this part not tested in the game yet). What the script would have shown there is
  still missing.
- **Scenery:** existing accounts get the starting versions of places that came with a newer game
  version. Without them the ground could have holes; only new accounts had them.
- **Hand-ins:** 144 places in quests and commissions never offered to hand over the item, and in 44
  places nobody gave the quest item, so the quest stood still there. The step gives the item
  now (needs the current resource pack). Tested with one weekly quest
  each in Nod-Krai and Snezhnaya.
- **Scenery:** the chairs and other furniture of the Tsaritsa's palace and the restaurant
  Podvorye are there; people sat in the air (needs the current resource pack; only the dining hall
  looked at in the game).
- **Tribes of Natlan:** when a bounty fails, its enemy is gone at once. It stayed there and could not
  be hit.
- **Quests:** hidden steps that wait for the same thing as the step in the quest log go on at its
  marker, and steps that play in a domain missing from the resource pack are skipped.
- **Blessing of the Welkin Moon:** the daily Primogems also arrive at 4:00 for players who are online
  at that time. It was midnight of the server before.
- **World quests:** about a dozen steps went no further after their talk, for example in the hidden
  Natlan and Snezhnaya quests.
- **Challenges in the open world:** scripts can add time, successes and failures. Some challenges
  in Inazuma could not be won, and the time in the Aranara dreams did not change (not tested in the
  game yet).
- **Sumeru:** solved seed puzzles are remembered (not tested in the game yet).
- **Battle Pass:** the tasks of the current season are shown, and every task counts
  now, Original Resin with `resinUsage` off too. Not tested in the game yet: the tasks for bounties, the
  theater, the tavern guests and the salesman in a friend's teapot. Tasks with stages also pay the
  items they show.
- **Battle Pass:** the "unlock" button disappears when the pass is already paid, for example with
  `battlePassPaidForAll` (PC only). Item 1201 unlocks the paid pass; it did nothing before (the item
  is not tested in the game yet).
- **Fragile and Transient Resin:** with `resinUsage` off the game says that you cannot hold more resin
  instead of an unknown error.
- **Weekly bosses:** the first three rewards of a week cost 30 Original Resin instead of 60 (the
  display in the game not checked yet).
- **Wonderlands:** objects that move stood twice as far away as they should, so moving platforms were
  not where the game drew them. Things on a moving platform can be collected now.
- **Shops:** goods with a limit could only be bought half as often as they should, because every
  purchase was taken off twice.
- **Reward multiplier:** the daily Primogems of the Blessing are no longer multiplied, they have their
  own setting.
- **Artifacts:** the enhancement screen showed the bonus values the wrong way round, as if the
  artifact got weaker.
- **Server start:** faster after a reboot of the computer, the scripts are read once instead of twice.

## v7.3.0-17 (2026-12-30)

> [!IMPORTANT]
> **This release needs the current resource pack** (`Server/card_game_rules.json`,
> `Server/wonderland_nodes.json`, `Server/wonderland_parts.json` and `Server/Wonderlands` are new;
> `Server/world_quest_starts.json` changed).
> Run `./ServerUpdate.sh` (Windows: `ServerUpdate.cmd`) in the server folder: it updates the jar,
> the start scripts, `data/` and a resource pack cloned with git. **A resource pack from a zip has
> to be replaced by hand.** Coming from v7.3.0-7 or older: see
> [Updating](docs/setup.md#updating).

### Highlights
- **The card game is nearly complete:** own decks, card shop, levels, weekly guests, tavern
  challenges, invitation duels and the TCG Player's Manual.
- **Miliastra Wonderland:** wishes, outfits, own halls, and own Wonderlands to play, build and share.
- **The official level editor works.** The first level made with it, "Who Is It?", comes with the
  resource pack.

Happy New Year 2027 to everyone!

### Added
- **Card game:** own decks that can be shared as a code, card levels and promotion duels, the shop,
  the guests and challenges in the Cat's Tail, invitation duels, Proficiency with Dynamic Skins, the
  TCG Player's Manual, and the special rules of 137 duels.
- **Miliastra Wonderland:** all 20 event wishes and the standard wish, up to 50 outfit plans, own
  halls with password and invitations, and a mail with the currencies.
- **Own Wonderlands:** play them from the list, build them with `/build` and share them as files
  ([guide](docs/wonderlands.md)).
- **The level editor**, "My Miliastra Wonderland": building, test play and publishing. About 300 of
  its 503 kinds of logic nodes work ([guide](docs/level-editor.md)).
- `editor download` puts the package for the level editor on your server. **Server owners should do
  this soon**, the official address does not offer 7.3.0 forever. GCLauncher 0.11.7 and newer gets
  it from your server for the players.

### Changed
- Card game autoplay plays better: it uses support cards and turns cards nobody needs into dice.

### Fixed
- "My Miliastra Wonderland" closed itself at once, because the client could not read the login answer.
- Card duels got stuck in "Reroll", and leaving one by teleport blocked all others until the next login.
- The card duel in the world quest "The Temple Where Sand Flows Like Tears" starts by itself.
- "Popular Wonderlands" opens without an error, and the Wonderland currencies are shown.

Everything in detail: [release notes](https://github.com/propanisen/Grasscutter/releases/tag/v7.3.0-17).

## v7.3.0-16 (2026-12-29)

> [!IMPORTANT]
> **This release needs the current resource pack** (`Server/theater_fights.json` and
> `Server/trial_avatar_builds.json` are new; `Server/world_quest_starts.json` and
> `ExcelBinOutput/RoleCombatLevelExcelConfigData.json` changed).
> Run `./ServerUpdate.sh` (Windows: `ServerUpdate.cmd`) in the server folder: it updates the jar,
> the start scripts, `data/` and a resource pack cloned with git. **A resource pack from a zip has
> to be replaced by hand.** Coming from v7.3.0-7 or older: see
> [Updating](docs/setup.md#updating).

### Highlights
- **The Imaginarium Theater can be played**, with every season from July 2024 to December 2026.
- The card game is tested on Android.

### Added
- **Imaginarium Theater.** Choosing the difficulty and the troupe, the acts with their enemies,
  stage effects and targets, characters joining after an act, the event cards between the acts, the
  credits, the rewards, the shop and the page of past performances. The season of July 2024 is
  played from the first act to the last in the hard mode, and acts 4 to 10 of December 2026 in the
  Lunar mode. In both tests the enemies were defeated by command, so how hard the acts are is not
  tested.
- The seasons run one after the other, a new one every Monday, starting with July 2024. After
  December 2026 they start again. `server.game.gameOptions.theater` changes this: `monthly` for a
  new season on the first of the month, `season` for one that stays, e.g. `"2026-12"`.
- The way in: the quest "Unbegun, Unending Story" starts from Adventure Rank 35, once the Prologue
  is finished.
- Opening characters you do not own are lent, with a fitting weapon and Artifacts.
- Friends can lend each other guest characters. (a fight with one is tested; the limits of 15
  supports per season and one per friend are not)
- Lunar mode with its two extra challenges and the Lunar Arcana cards. You cannot choose the card:
  the server draws it.
- Still missing: support from the audience, the wish list and the exchange of Lunar Arcana cards.
  The explanation of the extra challenges comes up every time the event cards are opened.

### Changed
- Camera poses that Wolfy sells in the theater are locked until you buy them for Toy Medals. Before,
  all of them were open. `/unlock all` opens them too.

### Fixed
- Every account had 10,000 Toy Medals from the start. They are set to 0 once, at the next login.
- Durin's quest could not go from the library of the Knights of Favonius into its domain. (not
  tested in the game yet)

## v7.3.0-15 (2026-12-27)

> [!IMPORTANT]
> **This release needs the current resource pack** (`Server/card_game_lessons.json` is new,
> `Server/world_quest_starts.json` changed).
> Run `./ServerUpdate.sh` (Windows: `ServerUpdate.cmd`) in the server folder: it updates the jar,
> the start scripts, `data/` and a resource pack cloned with git. **A resource pack from a zip has
> to be replaced by hand.** Coming from v7.3.0-7 or older: see
> [Updating](docs/setup.md#updating).

### Highlights
- **The card game can be played:** Diona's lessons, the first duels of its quest and duels against
  opponents in the world, with the rules and cards up to 7.3.0.
- **Autoplay:** a button on the card table lets the server play your cards.
- Kinich, Yae Miko and Alhaitham: wrong gauge, tower level and number of hits fixed.
- The travelling salesman of the Serenitea Pot sells his goods.

### Added
- **Card game.** The quest "Come Try Genius Invokation TCG!" starts from Adventure Rank 32, once the
  Prologue is finished. Diona's four lessons with all her explanations, the first duel against
  Sucrose and the duel against an opponent in the world are won in the game. After the quest step
  with the card case, opponents in the world offer a duel.
- The opponents play by themselves, some stronger than others: weakest in the quest, strongest in the
  boss duels. How well each one plays is this server's own choice; the game data does not say it.
- **Autoplay** in the card game: click the text at the lower left of the table, or press T, or L3 on
  a controller. The same turns it off again. It stays on for the next duels until you log out, and is
  not offered in Diona's lessons and the first duel against Sucrose. `/cards auto on` and
  `/cards auto off` do the same. The text is in 14 languages. (tested in the game in German with
  mouse, keyboard and controller; the other languages are not tested)
- On Android there is no button on the table: write `/cards auto on` in the chat before the duel. (the
  card game is not tested on Android)
- Still missing in the card game: building your own deck (every duel uses the starting deck), the
  card shop, rewards, card levels, invitation duels, weekly guests and duels between players. Some
  opponents cannot be played, because their characters have no rules yet. The game shows "It is
  still your turn" also when the opponent's turn begins.
- The card game runs on Linux and Windows with a 64-bit Intel or AMD processor. On other systems the
  rest of the server is meant to work as before. (not tested)
- The travelling salesman of the Serenitea Pot sells his goods. In the original he only comes at the
  weekend; here he stays all week and brings new goods every Monday. (tested in the game)

### Fixed
- **Kinich** could fire two Scalespiker Cannons with one full gauge. The gauge is empty after the shot
  and has to be filled again. (issue #4, tested in the game)
- **Yae Miko:** the last of three Sesshou Sakura stayed at level 1. All three reach the highest level
  now. (issue #4, tested in the game without constellations)
- **Alhaitham:** his Elemental Burst deals all its hits: 4 without mirrors, 8 with two mirrors.
  (issue #4, tested in the game)
- Opening the travelling salesman's shop hung the game, because the server did not answer.
- A trust rank reward that does not fit into the full furnishing storage says so instead of
  "Unknown error". (not tested in the game yet)
- The travelling salesman stood inside Tubby. He has his own place in each realm now. (tested
  in one realm)

## v7.3.0-14 (2026-12-26)

> [!IMPORTANT]
> **This release needs the current resource pack** (`Server/world_quest_starts.json` and
> `Server/withering_zones.json` are new).
> Run `./ServerUpdate.sh` (Windows: `ServerUpdate.cmd`) in the server folder: it updates the jar,
> the start scripts, `data/` and a resource pack cloned with git. **A resource pack from a zip has
> to be replaced by hand.** Coming from v7.3.0-7 or older: see
> [Updating](docs/setup.md#updating).

### Highlights
- **New home.** The project now has its own repository and is no longer a fork. The address is
  unchanged; updating works as before.
- One-time domains give the reward for their first completion, also for those completed earlier,
  and the Temple of the Lion can be finished.
- 174 more world quests can start, and "Witch's Homework" opens.
- Withering Zones in Sumeru can be cleared.
- City reputation with levels, rewards and the residents' requests.
- The world boss "Chimeric Shellspinner" in Snezhnaya can be fought.
- 377 places that stayed empty load their content, most of them puzzles.

### Added
- 174 more world quests can start. Their data only says that they wait for something, not for
  what; the start now follows the quest they belong to. A player who finished that quest long ago
  gets them at the next login. (two are played to their end, the others are not tested)
- "Witch's Revelation" opens after "Revelations by Chance" (tested in the game). The seven
  character quests in it start once the character is level 70. (Diona's and Qiqi's are played to
  their end in the game, the other five are not tested)
- "Witch's Homework" opens with "Unexpected Commission". Eleven of its twelve character quests can
  start. Only Varka's is not offered: no data says where its training dummies stand. (Mona's and
  Nicole's are played to their end, the others are not tested)
- Quests can set the party, lock it and give it back, and switch the named states of an area.
  (not tested in the game yet)
- Gadgets move along the numbered points the scripts give them, such as the Electroseelies of
  Inazuma and the beam emitters of the Sumeru desert. Before, they stayed where they were or
  disappeared. (an Electroseelie is followed to its chest in the game, the emitters are not tested)
- More script functions: values on gadgets (the hourglass trials), running challenges, regions,
  health in percent, map points and skipping time. (not tested in the game yet)
- Places and quests can turn the camera to what matters, such as a door that opens or a chest that
  appears. (tested in the game at one place)
- City reputation: points for finished quests, levels and their rewards, and the residents' weekly
  requests from level 2 on. (tested in Mondstadt; the other cities use the same code) What a city
  opens at level 2 opens too. (not tested in the game yet) Bounties and exploration are still
  missing.
- Reputation with the six tribes of Natlan: quests, levels and level rewards. (not tested in the
  game yet)
- Being wet makes the cold of Snezhnaya 20 % faster (tested in the game), swimming much faster and
  a fire slower (not tested). It snows lightly there; the data has no weather areas for it.
- Quests can show scenery for as long as they need it, such as the floating island of Nicole's
  quest. (tested in the game)
- The world boss "Chimeric Shellspinner" southeast of Port Belovodye stands in its arena, is marked
  on the map and gives its rewards. How much the original gives is not known, so the amounts are
  those of the other bosses. (tested in the game)
- Five parts of southern Snezhnaya were never loaded, so their enemies, chests and plants were
  missing. (only the arena of the new boss is tested in the game)
- Gardening in the Serenitea Pot: sowing in the fields, growing, harvesting and weeding. (not tested
  in the game yet)

### Fixed
- 377 places kept their content in a form the server did not read and stayed empty, most of them
  puzzles in Inazuma, Enkanomiya, The Chasm and Sumeru. They load now, and keep their progress.
  (not tested in the game yet)
- Withering Zones in Sumeru can be cleared: the branches no longer vanish by themselves, the
  guardians appear once all three are gone, and destroying the Withering Tumor opens the chest.
  (guardians, tumor and chest tested in the game; hitting a branch not yet)
- Objects that change their own state when hit, or tell the script of their area that something
  happened to them, were not heard by the server. (the second one is tested with a Withering Zone)
- 521 area scripts could not see the name of the timer, value or switch that called them, so
  lifts, wind currents and puzzles stopped halfway. (not tested in the game yet)
- 26 script functions that places and quests use were missing, and a script stopped at the
  first one it met. The remaining unknown actions are skipped, so the rest of the script still runs.
- The cold gauge of Snezhnaya is right at once when the player comes from another region. (tested
  in the game)
- "New chapter" messages of running quests no longer appear again at every login.
- Talks that take the player somewhere did not in 26 newer talks, among them the ends of several
  "Witch's Homework" quests. (not tested in the game yet)
- `/spawn` refused in the open world, because its limit counted everything the world had loaded. It
  only counts spawned entities now. (tested in the game)
- Scripts that wait for one certain gadget to change, such as one chest to be opened, never heard
  of it (81 places in 20 scripts). (one of them is tested in the game)
- A player who logged out in a quest room comes back outside, and the quest now goes back to
  entering it instead of waiting for something inside. (tested in the game)
- The links in the start message, on the wish pages and in the default announcement lead to this
  project. (not tested in the game yet)
- One quest with broken data no longer keeps the other quests from loading at login.
- Quests that begin a day after another one did not start: one of them has an incomplete condition,
  and that stopped the check for all of them. (not tested in the game yet)
- `/entity <config id> --state` made indestructible objects destructible. (not tested in the game yet)
- The Temple of the Lion could not be finished: its second challenge, "Number of times Frozen cannot
  exceed 5 time(s)", was unknown to the server and never began, so there was no reward and no way out.
  The same goes for three places in the open world. (tested in the Temple of the Lion)
- Two more kinds of challenges never began: reaching the places in time (27 places) and doing
  something a number of times (camp leaders, corner lamps, two quest domains). (not tested in the
  game yet)
- One-time domains, such as Eagle's Gate and the Temple of the Lion, give the reward for their first
  completion. Domains completed earlier are paid out at the next login. (tested in both
  domains)
- Domains that ask for a group of enemies, such as Eagle's Gate, counted as finished after the first
  enemy. They now finish when the whole group is defeated. 37 dungeons use this
  rule. (tested in dungeon 4020)
- The domain in scene 40016 (dungeon 4018) counted as finished after the first of its three puzzles,
  because the puzzle and the final fight had the same number. (not tested in the game yet)
- The flowers of the "Guardian Blade of Drifting Snow" and the "Wavebinder" had no rewards and could
  not be claimed. (not tested in the game yet)
- The reward tables in `rewards/` were copied once and never updated again. Unchanged files now
  follow each new version; a file you edited stays as it is. (tested with an update of a running
  server)
- Area scripts could not see their own settings when they used shared scripts, and a script with
  several shared parts got only the first one. (not tested in the game yet)

## v7.3.0-13 (2026-12-26)

> [!IMPORTANT]
> **This release needs the current resource pack.** Spawns, chests and drops moved into it.
> Run `./ServerUpdate.sh` (Windows: `ServerUpdate.cmd`) in the server folder: it updates the jar,
> the start scripts, `data/` and a resource pack cloned with git. **A resource pack from a zip has
> to be replaced by hand.** Coming from v7.3.0-7 or older: see
> [Updating](docs/setup.md#updating).

### Highlights
- The cold works: warmth and frost in Snezhnaya, Sheer Cold on Dragonspine.
- Peak of Vindagnyr has its warm and icy floor platforms.
- The weather follows the place from Mondstadt to Sumeru.
- Chests and search points that refused to open give their reward, and chests no longer stand
  there twice.
- Xiangling's story quest "Cooking Showdown" can be finished.
- The first login after a server start is faster.

### Fixed
- Quest hand-ins where the player picks what to give failed with "Internal server error" when the
  quest data calls them a group (15 quests; Xiangling's story quest is tested in the game), and when
  the quest never activates the hand-in by itself (77 hand-ins). Hand-ins that need no picking are
  accepted as well.
- The story quests of Xiangling and Mona ask for a dish whose recipe they never gave. The recipe now
  comes with the step, or at the next login for players who are already there. Xiangling also hands
  over the ingredients, as she says (tested in the game; Mona's quest is not).
- Chests and search points that refused to open give their reward: chests of the newer regions
  (under water, crude and Mora chests, Remarkable Chests), chests without a level, and search points
  whose script names no reward. They use the table of the same kind in the same region. An ordinary
  chest, Mora chests, chests under water, a Remarkable Chest and a search point are tested in the
  game.
- Chests and oculi of Nod-Krai, Fontaine, Natlan and northern Sumeru no longer stand there twice when
  the scene scripts have them as well (tested with chests in Natlan; not with oculi).
- Snezhnaya uses the 656 chests and 205 oculi of its scene scripts. The map list put its own next to
  them, twice, at made-up heights up to 150 metres off the ground, and its oculi were another item
  than the one the statues take. That list is gone. An oculus and a chest of the scripts are
  tested in the game.
- The server no longer adds level-88 guards of its own to the chests of the newer regions. They stood
  in towns, attacked from far away and are not in the original data. The enemies of the scene scripts
  stay.
- The chests from the map list in Fontaine, Natlan and northern Sumeru floated almost a metre above
  the ground. They are lowered by the average difference to the chests of the scene scripts.
- What a chest drops appears above it. It was moved 90 centimetres to the side instead of up, and fell
  through the ground where a chest stands low or on a slope. Not tested in the game yet.
- Music records in the open world give a record. In the newer regions, whose scripts do not say which
  one, it is the next record of the region that the player is missing (tested in Fontaine).
  A record that was taken stays gone; 80 places used to bring it back (tested in Fontaine).
- About 140 chests of the map list in Fontaine, Natlan and Nod-Krai were in it twice, a step or two
  apart, one of them often stuck in the ground. Each is there once now (needs the current resource pack).
- The chests of the map list that only hold Mora look like the plain boxes of their region, as in the
  scripts, instead of like Common Chests.
- The cold hurts. In Snezhnaya the warmth now runs out, the frost builds up and a full gauge costs
  health; waypoints take the frost away, and new warmth clears it at once. The server did not
  recognise the messages of the 7.3 client. The gauge is also there after a login in Snezhnaya (all
  tested in the game).
- The weather follows the place in Mondstadt, Liyue, Inazuma and Sumeru, such as the storm at
  Stormterror's Lair, the fog on Tsurumi Island and the desert. The rain on Yashiori Island stays
  off, because the data does not say when it ends. The later regions have no outlines in the data,
  so their weather does not change (tested in the game at Stormterror's Lair, on Tsurumi Island and in
  the desert).
- `/tp` to a far place goes through the loading screen. It moved the character at once, before the
  ground was there, and they fell out of the world (tested in the game).
- Broken Kresnik crystals and the floating energy balls in Snezhnaya give their warmth: each ball
  fills a fifth of the gauge. The server did not know this kind of ball (crystals tested in the
  game).
- Dragonspine has its Sheer Cold: the gauge fills in about 100 seconds, a full one costs health, and
  fire empties it (tested in the game). Dishes against the cold slow it down (tested with one of them).
  The same goes for the domains with a cold area (tested in Peak of Vindagnyr). Swimming speeds it up
  (tested in the game); snowstorms and being wet do not yet.
- The floor of Peak of Vindagnyr changes during the fight: warm platforms empty the gauge, icy ones
  fill it three times as fast (tested in the game).
- The first login after a server start took up to 40 seconds longer, because reading the map of the
  open world was slow. The server now loads it when it starts, and builds its map cache again when
  the scripts of the resource pack are newer (tested in the game).
- When several effects of the server were on the team at once, the client only showed the first.
- A chest from the map list that one player opened was gone for everybody on the server. Each player
  now has their own.

### Changed
- Spawns, chest, dungeon and boss drops and the point lists for chests, oculi and local specialties
  moved from `data/` to the resource pack (`resources/Server/`). **Update the resource pack together
  with the server.** Files of older releases in `data/` are no longer read and can be deleted. A file
  you have changed there is still used instead of the one in the pack; the server names both at the
  start. Shop, banners and the other settings stay in `data/`.

## v7.3.0-12 (2026-12-25)

> [!IMPORTANT]
> **Update with the script:** run `./ServerUpdate.sh` (Windows: `ServerUpdate.cmd`) in the server
> folder. It updates the jar, the start scripts, `data/` and a resource pack cloned with git.
> Coming from v7.3.0-7 or older, or with a resource pack from a zip: see
> [Updating](docs/setup.md#updating).

### Highlights
- Fishing works, with the world quest "Exploding Population".
- The announcements button in the Paimon menu opens and shows what changed in the last releases.
- The Training Guide opens.
- The game no longer freezes with Furina and Vodyanitsa in one party.
- Fixed characters: Aino, Collei, Skirk, Mavuika, Vodyanitsa and the Cryo Traveler.
- Enemies in quest domains have the level that the entrance shows.
- Leaving a quest domain early no longer strands the quest.

### Added
- Fishing. The fishing spots of the open world hold fish by day and by night, a fish comes to the
  bait it likes, and the pull decides the catch. The world quest "Exploding Population" can be played
  to its end, and the ordinary spot at Cider Lake gives its fish (both tested in the game). The other
  ordinary spots, the other baits and the fish that return after a while are not tested yet.
- Fishing changes to the Traveler by itself and back to the character from before when it ends
  (tested in the game). Only the Traveler can hold a rod; with anybody else nothing happened. If the
  Traveler is not in the party, they join just for the fishing (not tested yet).
- The announcements button in the Paimon menu shows the notes of the last five releases: the newest
  stands open, the older ones unfold. It works with the mouse and with a controller (both tested in
  the game): the left stick scrolls, the D-pad chooses a release and unfolds it, and a bar at the
  bottom shows the buttons of an Xbox or PlayStation controller. The game does not tell the page
  which buttons a player has changed, so Menu / Options sets the two for unfolding and closing.
  A page of your own at `data/hk4e/announcement/index.html` takes its place.
- The Training Guide in the Paimon menu gets an answer for the characters of the party, with their
  talents, and opens (tested in the game).

### Changed
- The mail about a new release is short: only its highlights, and where to find the rest.

### Fixed
- The Elemental Bursts of Aino and Collei leave their object on the field. The server removed it the
  moment it appeared (both tested in the game). The same rule covers Collei's Elemental Skill and
  Liney, not tested yet ([#2](https://github.com/propanisen/Grasscutter/issues/2)).
- The third and fifth constellation of the Cryo Traveler raise the talents by three levels, and the
  Traveler keeps these levels after changing the element and logging in again (tested in the game,
  [#2](https://github.com/propanisen/Grasscutter/issues/2)).
- A bonus on maximum HP (for example Vodyanitsa's fourth constellation) no longer sends server and
  client into an endless exchange that froze the game; tested in the game with
  Skirk, Escoffier, Furina and Vodyanitsa
  ([#2](https://github.com/propanisen/Grasscutter/issues/2)).
- Skirk's Serpent's Subtlety no longer fills itself. During Seven-Phase Flash her client reports
  "-1.4" five times a second; the server read the number from the wrong field and added 8 each time,
  so the bar stayed full and her Burst kept lighting up. The bar now follows what the client reports
  (tested in the game).
- Mavuika's Fighting Spirit follows the client's reports as well, so it no longer grows outside of
  combat; tested in the game.
- Bonuses on maximum HP are now a share of the base HP, like every other HP%. The Hydro resonance
  counted twice for one character and reached the others only later after a login, and of
  Vodyanitsa's three stacks only one counted (tested in the game).
- A place that a quest sets up now takes the place of the ordinary one. The game data names the
  groups that a quest replaces, but the server lost that entry while reading it, so both stood on top
  of each other. Found at the lake of the fishing quest, where "Fish" was offered twice.
- Leaving a quest domain early no longer strands the quest. In up to 28 quests, Archon Quest
  chapters among them, the first steps inside did not know the way back, so the quest stayed inside
  without a marker for the entrance until the next login. It now goes back to entering the domain.
  Found in Xiangling's Story Quest; going back at once is not tested in the game yet.
- Quest steps that act on several places at once do so. The server read a single number there and
  did nothing for a list: places were not cleared away (121 actions) or not told about the step (122
  actions), and some map points and story variables were not set.
- Enemies in quest domains have the level that the entrance shows. It follows the World Level; the
  server used the lowest level of the domain instead (16 instead of 81 in Xiangling's Story Quest in
  World Level 7; tested in the game).

## v7.3.0-11 (2026-12-24)

> [!IMPORTANT]
> **Update with the script:** run `./ServerUpdate.sh` (Windows: `ServerUpdate.cmd`) in the server
> folder. It updates the jar, the start scripts, `data/` and a resource pack cloned with git.
> Coming from v7.3.0-7 or older, or with a resource pack from a zip: see
> [Updating](docs/setup.md#updating).

### Fixed
- Skill objects of characters appeared twice, because the server added its own copy to the one the
  game makes. The copy attacked too, and Ororon's never went away. Tested in the game with Sayu,
  Layla, Nahida (Charged Attack and Elemental Burst), Lynette, Ororon, Yaoyao, Fischl and Sandrone:
  one object each. The rule covers the skills of all characters; the others are not tested one by
  one ([#1](https://github.com/propanisen/Grasscutter/issues/1)).
- Zhongli's sixth constellation heals: 40 % of the damage the Jade Shield takes comes back as HP, at
  most 8 % of the character's Max HP per hit (tested in the game).
- The Yuegui of Yaoyao's Elemental Burst stay until it ends and attack; the ring of the Wanderer's
  Elemental Skill stays too. The server removed them the moment they appeared (tested in the game).
- The leaf of the Sumeru weapons (Sapwood Blade, Forest Regalia, Moonpiercer) appeared twice, for the
  same reason as the skill objects. Tested in the game with Moonpiercer; the other two use the same
  rule.
- Chests with a choice ("pick one") can be opened: the game sends the choice in a field the server
  did not read. Tested in the game.
- Four gift boxes were empty on the server and could not be opened; they give their items again.
  Tested in the game.
- Quest steps whose enemies or objects never appeared: the game data no longer says which group a
  step loads, so the server now takes it from the group scripts, for 221 steps of all quest types.
  A quest that was stuck at such a step goes on after the next login. Tested in the game with a
  Tribal Chronicles act, played from start to finish; the other steps are not tested one by one.
- Random values of abilities no longer fall back to nothing, with a warning in the log, when the
  server starts the ability itself.

## v7.3.0-10 (2026-12-23)

> [!IMPORTANT]
> **Update with the script:** run `./ServerUpdate.sh` (Windows: `ServerUpdate.cmd`) in the server
> folder. It updates the jar, the start scripts, `data/` and a resource pack cloned with git.
> Coming from v7.3.0-7 or older, or with a resource pack from a zip: see
> [Updating](docs/setup.md#updating).
> The new teapot realms need the current resource pack; the script updates it too.

### Added
- Hangout Events, all 19 chapters: opening a chapter with two Story Keys, the branching story with
  its endings, starting again from any point seen before, gifts and pictures. A server-side test
  plays every chapter and reaches all 102 endings. In the game only the start of Kaeya's chapter is
  tested so far: opening it, the first talks and going on after a new login. Before this,
  every chapter was shown as open and none could be played. For Kaeya, Layla, Faruzan, Kaveh and
  Lynette the order of the steps is worked out from the story flow, not taken from game data.
- Serenitea Pot: the Natlan and Nod-Krai realms get their own start layout and main house (needs the
  matching resource pack). Saved realms that still have the borrowed layout of the first realm, and
  were never edited, get the right one. Both realms and their houses were visited in the game;
  saving furniture there is not tested yet.
- Character Story Quests (the ones opened with a Story Key): the quest menu shows which can be
  opened and what the others need, a rank or a quest. Before this, all of them were shown as locked
  and 25 of 49 could not start even when opened. A server-side test opens every one and plays it to
  its last step. In the game the list, the reason for a lock, opening
  Klee's quest and its first part are tested.
- Tribal Chronicles of Natlan: the tab is filled, and an act starts by itself at Adventure Rank 28
  once Natlan's Archon Quest has begun and the act before is finished. Same server-side test for all
  18 acts; not yet tested in the game.
- Everyone always has at least 8 Story Keys; used ones come back at once. `gameOptions.storyKeys`
  sets the number, `0` turns it off.
- `/teapot unlockmodule` and `lockmodule` accept every realm the resource pack has a layout for
  (1 to 8) instead of only 1 to 4.

### Fixed
- The welcome texts in `config.json` of a server first set up with an older release still named that
  release. The server brings them up to date at the start; texts you changed yourself stay.
- The older Story Quests (96 of their parts, up to about game 4.0) have the step order of older game data
  again, where steps run side by side. Klee's first goal was hidden behind a step the game no longer
  uses, and others stopped halfway. Newer ones have no such data; there a goal can be missing.
- Two newer Story Quests (chapters 2068 and 2074) stopped halfway because their steps waited for
  each other.
- A step that fails when "another quest is not finished yet" and a second condition is met failed
  at once and started again without end.
- Log uploads of the game no longer make the server close the connection each time; in long fights
  this could cause stutter and a disconnect (not yet confirmed in the game).
- Combat updates sent together are passed on once instead of once per part, and an alerted monster
  is reported with a path to its target.

## v7.3.0-9 (2026-12-22)

> [!IMPORTANT]
> **Update with the script:** run `./ServerUpdate.sh` (Windows: `ServerUpdate.cmd`) in the server
> folder. It updates the jar, the start scripts, `data/` and a resource pack cloned with git.
> Coming from v7.3.0-7 or older, or with a resource pack from a zip: see
> [Updating](docs/setup.md#updating).

### Added
- `log` command: `log normal` for the short log, `log dev` for all development messages, and
  `log <area> on|off` for one part of the server (for example `log quest on` or `log packets on`).
  Info, warnings and errors are always written. The setting after a start is `server.logging` in
  `config.json`. See [Log](docs/setup.md#log).
- Errors the server used to skip without a word are now counted. Each place writes one short line
  when it first happens; `log hidden` lists all places with their number and last error.

### Fixed
- Serenitea Pot, played in the game with 7.3:
  - Tubby's overview shows the realm, the Adeptal Energy and the Realm Currency, and it can be closed
    again. The coins can be collected.
  - Buying in the Realm Depot works.
  - The main house has its floors, walls and doors inside, and furniture placed there is saved.
  - Making furnishings works: the queue no longer says it is full, and furnishings can be speeded up
    and collected. They give Trust, and the Trust Rank rises.
  - A companion no longer comes back with a "?" next to it.
  - Leaving over the map no longer warns the owner as a co-op host when nobody is visiting.
  - The companions show up at Tubby. The teapot and its companions are now unlocked for every player
    who has finished *A Teapot to Call Home: Part II*; at the start the server adds what is missing
    for saved players. The Companionship EXP can be collected there.
  - A furnishing in the making can be cancelled and gives its materials back.
- Every gathering object sent to a player caused a hidden error, because the server looked up a
  method that does not exist before it read the right value. It reads the value directly now; found
  with `log hidden`.
- Quest camps no longer stay stuck until the next login. While the scene scripts were still loading,
  the server filled the world from a fallback list, and those monsters then kept the quest from
  placing its own. The fallback list is now used only for scenes without scripts. Checked on a
  running server: the doubled monsters are gone after a restart. A quest camp itself was not played
  with the fix yet.

### Changed
- `proto field` can swap two fields of a message while the server runs: move one to a free number
  first.
- The log starts a new file every day or at 100 MB, and old log files together stay below 1 GB.

## v7.3.0-8 (2026-12-21)

> [!IMPORTANT]
> **New: update script.** From this release on, `ServerUpdate.sh` (Linux) and `ServerUpdate.cmd`
> (Windows) update the server for you: the jar, the start scripts, `data/` and the resource pack.
> `config.json` and the database stay as they are.
>
> **Coming from v7.3.0-7 or older:** your server folder has no update script yet, and `git pull`
> does not help (a server from the release zip is not a git folder). Get the script once with the
> one-line command in [Updating](docs/setup.md#updating), then run it. From then on, run
> `./ServerUpdate.sh` (Windows: `ServerUpdate.cmd`) for every update.
>
> **Resource pack:** the script updates it when `resources/` was cloned with git. If you unpacked
> it from a zip, download [Grasscutter-Resource](https://github.com/propanisen/Grasscutter-Resource)
> again yourself.
>
> **Renamed:** `start.sh` is now `ServerStart.sh`, next to `ServerStart.cmd` on Windows. An old
> `start.sh` is left in place.

### Fixed
- Serenitea Pot: the main house is back in the realm on 7.3, and Tubby no longer floats in the
  air. The 7.3 client keeps placed furniture, the main house included, on field 9 of
  `HomeBlockArrangementInfo` and the fixed furniture on field 15; the server had the two the other
  way round. So the client never saw the realm's house and asked to place one. A layout already
  saved under v7.3.0-1 to v7.3.0-7 (placed furniture stored as fixed furniture) is moved back once
  when it is loaded. Tested in the game: the house stands, Tubby stands next to it, and the quest
  goes on.
- Serenitea Pot: own characters can be placed as companions again; before, the companion list
  offered only Paimon. The realm comfort (`HomeModuleComfortInfo`) carries the realm ID on field 8
  and the room comfort on field 5 in 7.3; the two were swapped. Tested in the game.
- Serenitea Pot: the client's two realm requests at scene entry (realm unlock info and placed
  furniture counts) are answered again; on 7.3 they arrived under new numbers and went
  unanswered. The furniture count reply now lists the placed furniture of the current realm.
  Tested in the game: both requests get their reply.
- Co-Op Mode: a domain left by the host no longer keeps the other players inside. Their game
  counted down "leaving automatically" and then stayed at 1 second; the server now takes them
  out to the domain entrance. Tested in the game.
- Co-Op Mode: leaving a friend's world uses the 7.3 request (command 26157); before, this
  number was mapped to another request. Tested in the game.
- 7.3 protocol check: every command number in use was compared with the 7.3 protocol names.
  Fixed: `GetUgcBriefInfoReq` (24156), `SceneEntityUpdateNotify` (26485, with its 7.3 fields),
  `_MoveTeamRsp` (24279), `InterruptGalleryReq` (5935); added `DelUgcReq`,
  `UgcSetUpAvatarTeamReq` and 45 numbers for requests the server knew only by name. Not yet
  tested in the game, apart from the co-op parts above.

### Added
- Co-Op Mode: inviting friends from your world into a domain team ("Co-Op Challenge" at the
  domain entrance). The host invites, the others accept, change characters and get ready. The
  host's "Enter" waits until every invited player has answered and everyone is ready; then all
  enter together. If everybody else refuses or leaves, the host gets a refusal and can invite
  again or enter alone. Tested in the game with two players, up to finishing the domain and
  claiming the reward.
- Update scripts `ServerUpdate.sh` and `ServerUpdate.cmd`: they fetch the newest release, check it,
  back up the old files, replace the jar and scripts, update `data/` without overwriting files you
  changed, and update the resource pack. `config.json` and the database stay as they are. See
  [Updating](docs/setup.md#updating). Tested on Linux; the Windows version is not yet tested.
- The release zip contains `RELEASE-NOTES.md`; the update script shows its important notes first.

### Changed
- `start.sh` is now `ServerStart.sh`, next to `ServerStart.cmd`.
- A closed game is noticed after 15 seconds instead of 30, so a co-op partner sees the player
  leave sooner. The 7.3 game sends no logout message when it closes. Tested in the game.

### Known issues
- Tubby's realm overview still shows placeholder values on 7.3 (trust rank, realm name, adeptal
  energy, companions, realm currency), although the server sends the values, and it cannot be
  closed. Workaround: do not open it; if you are stuck, an admin can `kick` you.

## v7.3.0-7 (2026-12-20)

> [!IMPORTANT]
> **Update the resource pack together with the jar:** run `git -C resources pull` in the server
> folder (or download [Grasscutter-Resource](https://github.com/propanisen/Grasscutter-Resource)
> again), then restart the server.

### Added
- Challenges made of parts: the Lua functions `CreateFatherChallenge`, `AttachChildChallenge`
  and `StartFatherChallenge` are implemented (134 scripts use them). Each part adds its success or
  fail weight; the whole challenge succeeds or fails at its counts, and when its time runs out it
  succeeds only if enough parts did. Parts that guard a gadget, survive, kill monsters or trigger
  in time are tracked; parts of other kinds never decide. Tested in the game with the three
  Guizhong Ballistas in *Turning Point* (Liyue Act III), which could not be finished before.

### Fixed
- Endless monster waves: the Lua function `EndMonsterTide` is implemented (4 scripts). In
  *Turning Point* the Fatui no longer keep coming after the script ends a wave. Tested in the game.
- A quest talk that sends the player into a dungeon from away from its entrance is no longer
  blocked, if a running quest step waits for exactly that dungeon and entry point. The guard in
  Liyue Harbor who leads to the Jade Chamber (*Turning Point*) stands about 190 m from the entry.
  Tested in the game.
- Quest steps that only wait for a talk missing from the talk data are skipped when the quest
  starts or when the player logs in, like the other unplayable steps (152 steps of Archon, Story
  and World Quests). *A Teapot to Call Home: Part I* no longer stops after the talk with Krst.
  Tested in the game.
- A quest step that waits for a talk already done for an earlier step of the same quest now
  counts it, when the step starts or the player logs in. *A Teapot to Call Home: Part I* no longer
  stops at step 1100808, which waits for the talk that finished step 1100815. Tested in the game.
- The server answers the 7.3 client's "teapot scene loaded" message (`HomeSceneInitFinishRsp`,
  CmdId 20565); before, it never answered. The missing main house in the realm (see the status
  page) is not fixed by it.
- Serenitea Pot: the client asked again and again which realm to choose, because the current
  realm (`HomeBasicInfo.cur_module_id`) went out on its 7.2 field number. It now uses 7.3 field 9
  and the question no longer comes. Tested in the game.
- A teapot layout saved by a 7.2 client is no longer sent back unchanged to a 7.3 client. 7.2 kept
  the placed furniture on a field that 7.3 reads as furniture groups. The saved bytes are now only
  resent if they were saved under the same game version; the furniture list the server keeps
  itself is still sent. Not yet tested in the game.
- 17 protocol classes that were not regenerated after earlier field corrections in the `.proto`
  files (for example `DeleteFriendReq`, `Reliquary`, `SetEquipBatchRsp`) are generated again, so a
  build from the repository matches the `.proto` files.

### Removed
- `data/version/7.0.0/`: login region data for game version 7.0, which this server no longer
  supports.
- `tools/data-patch-7.2.0/`: a one-time fix for the 7.2.0 resources, no longer used.

## v7.3.0-6 (2026-12-20)

> [!IMPORTANT]
> **Update the resource pack together with the jar:** run `git -C resources pull` in the server
> folder (or download [Grasscutter-Resource](https://github.com/propanisen/Grasscutter-Resource)
> again), then restart the server. Coming from v7.3.0-4 or older, the pack of v7.3.0-5 is needed
> too: it adds the block files of 31 scenes.
>
> **Also replace `data/DungeonDrop.json`** with the one from this release: an existing install
> keeps its old `data/` folder, and the old file leaves six artifact domains without rewards.

### Changed
- Tested in the game, from v7.3.0-5: no guards inside Nasha Town any more, and the crafting
  bench in Mondstadt works with the new bench handling as well.

### Added
- Co-op domains: "Co-Op" at a domain entrance now searches for another player. Two players who
  search for the same domain are matched, both confirm, the guest joins the host's world and both
  enter the domain together. The matchmaking packets use their 7.3 field numbers; until now only
  the three Stygian queues were matched, with 7.2 numbers. Tested in the game with PC and phone.

### Fixed
- Co-op: "Disband" (host) and leaving the co-op world did nothing, so the host stayed in co-op
  mode alone (1/4) until logging in again. The 7.3 request (8236) is now handled. Tested in the
  game.
- Six artifact domains (Midsummer Courtyard, Valley of Remembrance, Domain of Guyun) gave no
  reward at all and the reward tree could be used again and again: their 2-star artifact list in
  `data/DungeonDrop.json` was empty, so the whole reward was refused. The lists are filled again.
  Update `data/DungeonDrop.json` from this release; the server reloads it without a restart.
- Domains: when the whole team fell or drowned, the game showed 0 revives and none of Revive,
  Restart or Leave could be chosen. The server now sends the domain's own death notice with the
  revives left (from the domain data, often 10) and answers all three choices: Revive brings the
  fallen characters back at 40 % HP at the domain's checkpoint, Restart starts the domain again,
  Leave exits it (with the 7.3 field numbers of the reply). Tested in the game.

## v7.3.0-5 (2026-12-20)

> [!IMPORTANT]
> **Update the resource pack together with the jar:** run `git -C resources pull` in the server
> folder (or download [Grasscutter-Resource](https://github.com/propanisen/Grasscutter-Resource)
> again), then restart the server. This release needs the new pack: it adds the block files of
> 31 scenes, without which quest rooms such as the night version of Nasha Town cannot be entered.

### Added
- `/quest skip [mainQuestId] [steps|all]` for operators and `/gm quest skip` for players finish
  the current quest step the regular way, as if it had been played. Meant only as
  an emergency fallback for a stuck quest; stuck quests are fixed at the cause. Not yet tested in
  the game.
- A 5-star character drawn again at C6 also brings one Masterless Stella Fortuna, the material
  for the Lv. 95 and Lv. 100 breakthroughs, next to the 25 Masterless Starglitter. The wish card
  shows it. Tested in the game.

### Fixed
- Nod-Krai Act VI never started: the first steps of its quests only wait for a placeholder in
  the 7.3 data. It now starts after Act V at Adventure Rank 28, like Acts V and VII. The story
  walk now gets through Nod-Krai Act X and Snezhnaya Act VIII.
- Nod-Krai Act VI, *The Night the Moon Returns Home*: the quest stopped at step 602731 and its
  entrance to the night version of Nasha Town was locked. The hidden steps come in the right
  order now and the entrance is unlocked when the quest starts. Tested in the game up to the talk
  with Columbina (steps 602703 and 602704).
- Liyue Chapter I Act II: after buying the silk flowers the quest did not go on. The follow-up
  talk with Zhongli was turned down because the client reports it with the flower seller, the
  person the conversation started with. Follow-up talks now accept the NPCs of the talks that
  lead to them; 784 talk chains in the data change NPC like this. Tested in the game.
- Liyue Chapter I Act II, "grind the silk flowers": the bench in Liyue Harbor offered no "Craft",
  so the quest could not go on. The bench placed by the server hid the prompt; its own
  interaction is now off, the bench stays visible and "Craft" works. Tested in the game in Liyue
  Harbor; the other benches of this kind (Mondstadt and others) are not yet tested with it.
- 31 scenes had group scripts but no block file, so their quest rooms could not be entered (for
  example dungeon 1282 of Nod-Krai Act VI). The resource pack now has them.
- Nasha Town: chests at explore points no longer bring level-88 guards inside the town. Not yet
  tested in the game, and other towns are not checked yet.

## v7.3.0-4 (2026-12-19)

> [!IMPORTANT]
> **Update the resource pack together with the jar:** run `git -C resources pull` in the server
> folder (or download [Grasscutter-Resource](https://github.com/propanisen/Grasscutter-Resource)
> again), then restart the server. Coming from v7.3.0-2 or older, the old pack lacks the 7.3
> quests, items and characters.

### Changed
- Tested in the game, from v7.3.0-3: Odette (partner attacks and burst), the Pyro Regisvine,
  Painted Echoes (trace effects, kept after a relog) and the login without the mute list error.

### Added
- With the weekly banner rotation on, the Chronicle banner (choose any 5-star) is offered too,
  as its own tab between the rotating banners and the standard banner. Order: beginners' wish,
  rotating banners, Chronicle, standard. New option `bannerRotation.chronicle` (default `true`)
  turns it off.
- The weekly rotation no longer shows the event weapon banners: beginners' wish, event character
  banner, Chronicle, standard. New option `bannerRotation.weaponBanners` (default `false`) brings
  them back.
- docs/differences.md lists the general store that sells 5-star artifacts of every set (20,000 Mora each).

### Fixed
- Chronicled Wish (7.3): the banner showed "A000" instead of the characters to choose from, and
  confirming a choice did nothing. The choice list was still on a placeholder field number; it is
  field 829 in 7.3. Tested in the game: Danica and Anastasya can be chosen, and "Cancel course"
  frees the choice for another one, as in the official game.
- Wishes on the Chronicled Wish and other Epitomized Path banners always played the Capturing
  Radiance animation, even without a 5-star. Field 400 of the wish response means "50/50 won by
  Capturing Radiance" in 7.3; it is now only set for such a pull. Tested in the game: the
  animation matches the result again and wishes can be skipped.
- Buying Intertwined or Acquaint Fates in the wish screen (7.3) hung until the game reported a
  connection timeout: the request (24469) had no handler. It now buys the Fates with Primogems,
  exchanging Genesis Crystals first when needed. Tested in the game: the purchase dialog
  (Primogems plus Genesis Crystals) goes through without hanging.
- Serenitea Pot (7.3): the realm's basic-info request (25828) was not handled; it is now answered.

## v7.3.0-3 (2026-12-19)

> [!IMPORTANT]
> **The resource pack was updated to the 7.3.0 game data.** Update it together with the jar:
> run `git -C resources pull` in the server folder (or download
> [Grasscutter-Resource](https://github.com/propanisen/Grasscutter-Resource) again), then restart
> the server. With the old pack, the 7.3 quests, items and characters are missing.

### Changed
- Needs the updated resource pack (Grasscutter-Resource with the 7.3.0 game data): update it
  with `git -C resources pull`. It adds the 7.3 quests, items, characters and Miliastra
  outfits. The full test run passes with it (1890 tests; only the three MongoDB tests that need
  a live database fail on the test machine). The pack also brings the Pyro Regisvine in Liyue
  back to its spot; before, a different boss appeared there (not yet tested in the game).

### Added
- `tools/windows-hotfix-mirror.py` hands the official Windows hotfix data out from the download
  mirror: the admin downloads it once with the unpatched game, the script copies it into the mirror
  and writes the matching region file (see "Windows hotfix data" in `docs/setup.md`). Optional:
  without it, Windows clients start as before. Tested: a client without the hotfix downloads it
  from the mirror.
- `data/version/7.3.0/OSRELWin7.3.0.json.disabled`: the region file for the hotfix of December
  2026, switched off. Rename it to `.json` once the mirror holds that hotfix (see
  `docs/setup.md`).
- `shopprobe` has more switches for the Miliastra inventory and outfit fields (`inv`, `invsend`,
  `invadd`, `costume`, `costumeunset`).

### Fixed
- Odette: her automatic attacks on her summoned partner now fire. Not yet tested in
  the game.
- Morning Wind Chronicled Wish: Danica and Anastasya are in the card list. Not yet
  tested in the game.
- Costumes and trace effects (7.3): the owned trace effects list moved to field 1 of
  `AvatarDataNotify`, so the game sees them again. Not yet tested in the game.
- Snezhnaya (Chapter VII): Acts II and IV to VIII had no start rule, so the story could stop
  after an act. Each act now starts at Adventure Rank 18 once the act before it is finished, as
  the game's notices and guides describe it. Not yet tested in the game.
- Quests of 7.2 and 7.3: the quest table of the new game data has no finish or fail conditions
  for 1337 steps (Snezhnaya Acts V to VIII, the new World Quests and others), so those steps
  could never finish. The server now takes them from the per-quest files instead. Their start
  conditions are missing in every data file; in the 120 quests where every step lacks one, each
  step now starts once the steps before it in order are finished, as in the 7.2 data (derived).
  On the story walk, Snezhnaya Acts V to VIII now play to the end (23 steps skipped for missing
  scene scripts); before, Act V stopped after its first step. Not yet tested in the game.
- The mute list the game asks for at every login now gets an (empty) answer. Not yet tested in
  the game.
- The server chat account (uid 99) now has a Miliastra profile, so the game no longer logs an
  error for it at login. Not yet tested in the game.
- Miliastra outfits and inventory use the 7.3.0 field numbers for the outfit data, emojis and
  transfer effects. The outfit screen (Look-Kombi) still shows "No clothes available"; the
  Windows hotfix data does not change that.
- Miliastra tests still expected 7.2 values (packet numbers, field numbers, 21 banners, 12 hall
  themes, restored outfit pieces). The banner test waits for the 7.3 number of one field.

## v7.3.0-2 (2026-12-18)

### Added
- `tools/windows-client-7.3.0.py` downloads the Windows client 7.3.0 from the official download
  server while it still hands out 7.3.0 (see docs/setup.md, Requirements). Tested with a full
  download.
- `server.game.gameOptions.disabledActivities` turns single events off by id (see
  docs/setup.md, Events).
- `/gm oculi` works as another name for `/gm oculus`.
- Miliastra Wonderland: every account gets 1,000,000 of each Wonderland currency once, at its
  next login (`server.game.gameOptions.miliastraStartCurrency`, 0 turns it off). The game does
  not show it yet.
- `shopprobe` (console, permission `server.shopprobe`): test switches that leave single shop and
  Wonderland inventory fields out, to find field numbers. Nothing is kept after a restart.
- `/gm wonderland` (or `/gm hall`) goes into the Miliastra Wonderland hall, and back to Teyvat
  from a hall. The game enters the hall by itself only right after the Wonderland figure is made.
  Not yet tested in the game.

### Fixed
- Miliastra Wonderland (7.3): the game kept asking to make a figure, even after making one. The
  figure now unlocks the Wonderland, and after a new login the figure is no longer Venti. Tested
  in the game.
- Miliastra merchant (7.3): it was empty or showed the Teyvat shop. It now shows its tabs and
  goods; goods are paid with Primogems for now, and bought goods show "maximum quantity". Tested
  in the game.
- Shops (7.3): every purchase was blocked by "maximum Masterless Stella Fortuna reached". The
  buy limit used the wrong field number. Tested in the game.
- Miliastra outfits are saved the way the game lists them (every piece in the costume set), and
  outfits from the creation screen are no longer turned down as not owned. The outfit screen
  (Look-Kombi) still hangs. Not yet tested in the game beyond that.
- Tutorial tips: read tips are stored under their codex ID too, so the full codex shows them as
  read. Not yet tested in the game.
- Serenitea Pot: placed furniture used a placeholder field number with 7.3.0, so it never reached
  the game. Not yet tested in the game.
- Logging in during a quest step with a rewind point (for example "Talk to the Count at the
  Northland Bank") moved the player back to that point from anywhere in Liyue Harbor. It now
  applies only within 30 m of the point instead of 200 m. Tested in the game.

### Tested
- Android with 7.3.0 on a phone: installing the app, the launcher window with the server check,
  login, the game download from the server's mirror and playing work.

## v7.3.0-1 (2026-12-17)

The server moves to game version **7.3.0**. A 7.2.0 client can no longer connect; players need
the 7.3.0 game, on PC with the new client patch. **Accounts and save data carry over**: a 7.2.0
database works unchanged (tested with a copy of one). Back it up first; the steps, with going
back, are in [Moving to a new game version](docs/setup.md#moving-to-a-new-game-version-720--730).
The game data is the same as for 7.2.0, so the resource pack stays.

Tested in the game with 7.3.0: login, mail, reviving, achievements, the map, cooking, forging,
crafting, weapon and character level-ups, the friend list and domains. The story walk
(server-side) finishes the same 709 main quests as with 7.2.0. Everything else is not yet
checked with 7.3.0.

### Changed
- Network protocol moved to 7.3.0: new message numbers and field numbers. Server parts that read
  messages by hand (investigation rewards, city reputation, monster sightings, mail ids) use the
  7.3.0 numbers. These have tests.
- Start scripts, release files and texts name `grasscutter-7.3.0.jar`.
- Android: the region file for 7.3.0 (`OSRELAndroid7.3.0.json`) is included.
- Android download mirror: `tools/android-mirror-7.2.0` is replaced by one guided script,
  `mirror.py` in Grasscutter-Android's `server-mirror` folder. It asks for the device (phone or
  Waydroid), copies the game data from it, downloads the rest, checks every file and writes the
  values for the region file. See [Android download mirror](docs/setup.md#android-download-mirror).

### Fixed
- Logging in again put the player back at the same spot every time when an open quest had a
  rewind point (for example *Rite of Descension* waiting at "Talk to Paimon" pulled the player to
  Liyue). The rewind point now applies only when the player logged out within 200 m of it.
  Not yet tested in the game.
- A second login while the old connection was still open could load an older position: the old
  session is now saved before the new one loads.
- Battle Pass: the intro and the three-reward choice came at every visit. Not yet tested in the
  game.
- Crafting failed with a full-weight message and the inventory showed a capacity of 0. Tested in
  the game.
- Outfits in the shop showed a Mora price instead of their real currency. Not yet tested in the
  game.
- The handbook's domain list was empty. Not yet tested in the game.

### Known problems
- Miliastra Wonderland does not open: the game says it is not possible in multiplayer.
- Android has not been tested with 7.3.0 yet.
- Some parts read or send messages by hand with 7.2.0 numbers and probably do not work with
  7.3.0 yet: offerings (such as the Frostbearing Tree), the artifact transmuter, Stygian
  Onslaught, Miliastra Wonderland, Adventure Rank level rewards, quick-opening domains, moving
  team members, Spiral Abyss record notices and the loading fade. Their tests still pin the 7.2.0
  numbers; they are tagged `pending73` and left out of CI until these parts are ported.


## v7.2.0-31.3 (2026-12-15)

### Added
- Resource pack: about 6,900 open-world groups the pack lacked
  (monsters, chests, gather points, viewpoints), taken from
  [Open-Shen-Resources](https://gitlab.com/ys4e/open-shen-resources) (AGPL-3.0). They have few
  or no triggers: puzzles in them do nothing, and missing quest steps stay missing. Spiral Abyss
  scripts are left out on purpose. Not yet tested in the game.
- Domain stand-ins now check that their group holds the monsters of every wave before they start.
  The imported groups share some of their ids but not their layout. Such a domain does not start
  its stand-in, as before, instead of waiting forever for monsters. This has a test.

### Fixed
- A friend request sent to an offline player crashed that player's Android client at the next
  login: the server pushed it while the world was still loading. It now comes with the friend
  list, which the client asks for itself. This has a test; not yet tested in the game.
- The chest achievements of Mondstadt and Liyue ("open … chests in Mondstadt/Liyue") stayed at 0. They
  use an older trigger than the other regions, which the chest count skipped. Chests opened before
  this fix are not counted afterwards. This has a test; not yet tested in the game.
- The achievements for ley line blossom rewards ("claim … blossom rewards") never counted. Each
  claim now counts. This has a test; not yet tested in the game.
- Chests in the separate map scenes 100 to 103 and 51195 never counted for their
  region's chest achievement: the pack had their area outlines only under hashed file names. The
  resource pack now has them under the names the server reads. Not yet tested in the game.
- Puzzles that switch on extra parts while you solve them kept those parts after a restart of the
  puzzle. In Cloud Retainer's domain (*Custodian of Clouds*) the second torch row then failed even
  when lit in the right order. A restart now clears them. This has a test; tested in the game.
- Spiral Abyss with `tower.rotate` on: the rotation also picked rotations whose floors have no
  scripts and open onto empty rooms. It now cycles only through playable ones, as the config text
  says. Off by default, so default servers are not affected. This has a test.
- Things a puzzle script adds on its own, such as the light beam over a solved crane statue in
  Jueyun Karst, were gone after a re-login or a teleport. The server now saves them and puts them
  back when the area loads. A restart of the puzzle clears them. This has a test; tested in the
  game.
- Account page (`/account`): with a mouse, the page jumped on every click into a field. That move
  is meant for phones, where the keyboard covers the form, and now happens only on touch screens.
  Not yet tested.
- Account page: opened without `?lang=`, it now shows English instead of the browser's language.
  GCLauncher passes its own language.

### Known issues
- Co-op: domains together do not start (the co-op domain lobby is missing), and the host stays
  in co-op mode after the guest leaves until they log in again. Walking around together works.
- A domain in the Chasm scene 1024 gave its reward, but its exit portal did not appear.

## v7.2.0-31.2 (2026-12-15)

> [!IMPORTANT]
> **Update the resource pack too.** Most of the fixes below are in
> [Grasscutter-Resource](https://github.com/propanisen/Grasscutter-Resource).

### Fixed
- The three crane statues on the peaks of Jueyun Karst (Liyue) did not turn to their next position.
  The client reports the position after every turn, and the statue's script knew only two of five.
  Tested in the game: the statue turns and its cutscene plays.
- 44 kinds of devices in all regions (about 515 places) reported their new state and the server
  ignored it, because they had no control script: fire basins and stoves in Sumeru, Natlan and the
  north, cages, electric switches, lasers and others. They now keep the state they report. Not yet
  tested in the game.
- Devices with several triggers on one button (159 groups): the server ran each action before it
  checked the next condition, and in no fixed order. It now checks all conditions first. This has a
  test.

## v7.2.0-31.1 (2026-12-14)

> [!WARNING]
> **Coming from v7.2.0-30 or older? Update the resource pack too.** The jar alone is not enough.
> Stop the server, run `git -C resources pull` in the server folder (or download the pack again if
> you got it as a ZIP), then replace the jar. Without
> the new game data in [Grasscutter-Resource](https://github.com/propanisen/Grasscutter-Resource),
> Battle Pass missions and about 2,400 other entries of 7.2 are missing. If you already updated the
> pack for v7.2.0-31, there is nothing new to download.

### Fixed
- Battle Pass: the window for choosing the basic rewards opened every time the pass was opened. The
  server now asks only until a plan was chosen for the season. The tick "do not show again" is
  saved too and keeps the plan for later seasons. Tested in the game: the window and the season
  video no longer come back. A new season starts every six weeks for every player: level, points,
  claimed rewards and the video start over. This has a test.

### Changed
- Documentation: there is a [wiki](https://github.com/propanisen/Grasscutter/wiki) with easy guides.
  The four long quest lists moved there from `docs/`.

## v7.2.0-31 (2026-12-14)

> [!IMPORTANT]
> **Update the resource pack too.** This version goes with new game data in
> [Grasscutter-Resource](https://github.com/propanisen/Grasscutter-Resource). Stop the server, then
> run `git -C resources pull` in the server folder and replace the jar. Without it, the Battle Pass
> missions of 7.2 and the new entries below are missing.

### Added
- Battle Pass: a reward plan can be chosen when the pass is unlocked (choosing one worked in the
  game). The choice is saved. A level that was claimed cannot be claimed again under another plan;
  this has a test. Neither that nor the saving is tried in the game yet.
- Resource pack: about 2,400 more entries of the 7.2 game data, among them achievements, recipes,
  furniture, people, gadgets and Battle Pass missions. Existing entries stay as they were; one
  quest got two more steps and one city two more areas.

### Fixed
- 33 messages the server already had code for were never sent or never understood, because their
  7.2 numbers were unknown: among them deleting a friend, viewing a friend's characters, adding a
  party slot, the answer to a co-op or Serenitea Pot visit request and the "new" marks. Each number
  was checked against the 7.2 protocol dump. Not yet tested in the game.
- World Level: the button in the menu that lowers it by one, or brings it back up, now has an
  answer. There is no waiting time between changes. Tested in the game (5 to 4 and back).
- Raising a character above level 90 in the character menu: the request was unknown in 7.2, and the
  table with its costs was only loaded after using the command. If the server refuses, the game now
  gets an error instead of no answer. Tested in the game: 90 to 95 to 100.
- Battle Pass: the reward track needs one reward plan per block of ten levels and the season of
  7.2 (7200). The server sent four plans and season 7100. Tested in the game: the track shows and
  rewards of both rows can be claimed.
- *Rite of Descension* (Liyue, Act I): after the escape from the guards and the film with the
  stranger, the quest stopped until the next login. In that moment the 7.2 client never reports
  the film as finished. The server now sees that the film has ended when it puts the player next to
  the stranger. Tested in the game.
- Domains that a puzzle opens (for example after guiding Seelies) stayed locked after
  the puzzle was solved: the 7.2 number of the message that opens them was unknown, so it was
  never sent. It is CmdId 23381 with point field 1 and scene field 4 (from the 7.2 protocol dump).
  The opened entry is also saved, so it stays open after a relog. Tested in the game: after the
  Seelie puzzle near Wolvendom the domain can be entered, on a fresh account and after a relog.
- Weekly boss domains: the reward flower after the boss (e.g. Dvalin) could not be claimed. With
  scripts in the open world turned on, the server treated it as an ordinary chest, which has no
  drop there, so nothing happened; it now goes to the domain reward route. Tested in the game with
  Dvalin (level 40).
- Dvalin, weekly boss domain: he died right after flying away. A monster ability that its data lists
  twice was counted twice, which shifted the numbers of all later ones. Tested in the game: he comes
  back for the second phase.
- Adventurer Handbook, Domains: the list stayed empty. Two flags of each domain entry still had
  placeholder field numbers (20001, 20002); in the 7.2 protocol dump they are 12 and 13. Both are
  always sent as true, so which is which does not matter. Tested in the game: the domains are
  listed again. With these flags the client also offers to enter a domain a puzzle opened.
- Three more server messages get their 7.2 numbers, checked against the 7.2 protocol dump:
  removing a character, removing a quest and the reply to a character's extra level. They were
  never sent before. Not yet tested in the game.
- Recipes, forging blueprints and other unlock items from chests and rewards no longer come
  several times with the reward multiplier (`rates.rewards`). In the data they are plain
  consumables with a stack of 2000, so they were scaled like materials. Not yet tested in the
  game.
- Battle Pass missions make progress. The list of what counts towards them was built before the
  game data was loaded and stayed empty, so no mission ever counted. Tested in the game with the
  daily login mission.
- World Level: the menu shows the button that lowers it. The client was never told the highest
  unlocked level (`PROP_PLAYER_WORLD_LEVEL_LIMIT`). Lowering and raising it worked in the game
  and the button now comes without a command.
- Battle Pass: the season video played every time the pass was opened. The message around the season
  has a "viewed" flag of its own that was never set. It now plays once per season. Tested in the
  game.
- Battle Pass: a player who is online when a season ends (every six weeks, at the daily reset) gets
  the new season at once instead of old missions until the next login. Not yet tested in the game.
- `give` and `spawn` understand options with a space again: `give 104300 -n 10` was taken for an
  old form and turned into a main stat. A target such as `@10001` after a short form (`x10`) is no
  longer dropped.

### Changed
- Documentation: `docs/story.md` and `docs/status.md` are short again. The technical parts moved to
  `docs/dev/` (`story-walk.md`, `story-playtest.md`, `quest-data-gaps.md`).
- The welcome banner ("This server is free and open source") is shown to a new player once instead
  of 30 seconds after every login, and in the game's own text colour instead of a pink gradient.
  Tested in the game.
- The server's chat contact is Keqing with her name card instead of Lumine (`serverAccount` in
  `config.json`; an existing config keeps its values). Its picture now also carries the profile
  picture id. Tested in the game.

## v7.2.0-30 (2026-12-13)

### Changed
- Quest areas keep open-world enemies away within 100 m instead of 200 m
  (`questing.monsterFreeRadius`).
- The four-commission bonus is claimed at Katheryne again, as on the live game. The server
  used to hand it out by itself the moment the fourth commission was done, so Katheryne only
  ever said it had already been claimed. The claim request (7.2 command 20001) matches the 7.2
  protocol dump. Not yet tested in the game.

### Fixed
- Quest roadblocks and hilichurl camp objects ("clear the obstacles", "clear the monster camp",
  e.g. *In the Aftermath*) could not be destroyed: the data flags them invincible like almost
  every gadget, which gave them infinite HP. Roadblocks, tents, totems, watchtowers, pots, piles,
  platforms and targets get their configured HP now. Tested in the game: *In the Aftermath*
  (roadblocks and totems) can be finished; tents and watchtowers are not yet tested.
- Dvalin's ruins, third seal: the seal battle spawned only one of its three enemies, so it always
  ended as failed. The quest-area rule took the battle's enemies for open-world ones; enemies a
  group script adds itself (AddExtraGroupSuite) now always spawn. Tested in the game.
- Electro Hypostasis: the rebirth prisms appear again. The server skipped them as gadgets the
  client creates on its own, but a recorded fight showed the client never creates them, so the
  boss healed back up with nothing to destroy. The server now spawns them (also the Elite
  variant's three prism sizes). Tested in the game on the open-world Electro Hypostasis; the
  Elite variant is not yet tested.
- 140 protocol classes are regenerated from their `.proto` files. The 166 field numbers that
  v7.2.0-17 took from the 7.2 protocol dump ("166 placeholder fields get their 7.2 numbers")
  were only in the `.proto` files; the checked-in Java classes the server is built from still
  had the old placeholder numbers, so none of them reached the game. Not yet tested in the game.

## v7.2.0-29 (2026-12-13)

### Changed
- Spiral Abyss: a new period starts every month on the 16th at 04:00 (server time), as on the
  live game, and floors 9-12 start over then; floors 1-8 stay. Before, the shipped
  `TowerSchedule.json` window ran from 2022 to 2030, so nothing ever reset and the client showed
  "reset in 0 d 0 h". A configured window of up to 45 days is still used as it is; the daily
  rotation (`game.tower.rotate`) is unchanged. The countdown to the 16th shows in the game
  (2026-12-13); the reset itself has not happened yet.
- Spiral Abyss: floors 1-8 are no longer handed over as cleared. `game.tower.skipEntranceFloors`
  now defaults to `false`, so the corridor is played once, as on the live game; an account
  without any record for floors 1-8 gets floor 1 opened. Servers that keep `true` in their
  `config.json` keep the old behaviour. Tested in the game on 2026-12-13: after resetting,
  floor 1 is open and floors 2 to 8 are locked.

### Fixed
- Spiral Abyss showed "Floor 0 - Chamber 0", "Stage conditions to be met" instead of the star
  conditions, and "reset in 0 d 0 h": several 7.2 field numbers of the Abyss packets were
  placeholders or swapped (the period's start and end time among them). They now follow
  LunaGC 7.2 (by the author of the 7.2 protocol dump): `TowerAllDataRsp`, `TowerCurLevelRecord`,
  `TowerLevelEndNotify`, `TowerLevelStarCondData` and `TowerMonthlyBrief`, with their Java
  classes regenerated. Tested in the game on 2026-12-13: the countdown shows the days left, and
  floor 1, chamber 1 shows its number and star conditions and can be cleared. Later chambers and
  floors are not yet tested.
- Snezhnaya Act I, "Take a picture for Paimon": four wild, fighting bears stood on the spot of
  the two peaceful bears meant for the photo, and the photo bears could be hurt in the fight
  (found on 2026-12-13). On the live game the quest group replaces the wild one there. The rule
  that keeps open-world enemies away from a running quest now also counts groups that a later
  step of the quest removes (here 133700004, removed by step 701109) as the quest's own, so the
  wild bears of 133700017 are not spawned while the quest runs. Not yet tested in the game.
- The teleport fix of v7.2.0-28 was described wrongly: scene 3, point 25 is the portal at
  Stormterror's Lair in Mondstadt, not the Spiral Abyss portal, and it worked only because the
  Abyss happened to be open on the tested account. The rule is now what the game data says:
  portals marked as open from the start (`"type": "PORTAL"`, `"unlocked": true`, four in
  scene 3) can always be used. Teleporting to the Stormterror's Lair portal was tested in the game
  on 2026-12-12 (with the old rule).
- Stormterror's Lair: the wind current up to the portal never came back. When the three Seelies
  reach their courts, the script unlocks it as a scene "force" (`UnlockForce(37)`). The server
  kept forces only in the scene's memory and sent nothing but force 1 at login, so after logging
  out the wind current was gone, and the solved puzzle never unlocks it again (found on Android
  on 2026-12-12). Open-world forces are now saved for the world's owner and sent when the scene
  loads. For players who solved the puzzle before, `scene/force_unlock_by_variable.json` restores
  the force from the group's saved variable. Tested in the game on 2026-12-12: the wind current
  was back after the restart without solving the puzzle again. Tested again on 2026-12-13 with
  an account that had not solved it: the wind current appears after the third Seelie and is still
  there after logging out, a server restart and logging in; the Seelie courts stay lit.

## v7.2.0-28 (2026-12-12)

### Changed
- Open-world enemies no longer stand around quest places: while a quest step with a map marker
  runs, enemies of groups that do not belong to a quest are not spawned within 200 m of the
  groups the step works with (`questing.monsterFreeRadius`, `0` turns it off). The marker
  position itself is client data, so this covers about 2000 steps in Teyvat with a known place;
  steps that only talk to someone are not covered. Not yet tested in the game.
- The README is shorter: the status table only says what works in a few words, details stay in
  `docs/status.md`. The account page details moved to `docs/setup.md` (Player accounts).

### Fixed
- Steps that roll their quest back when they finish (retry branches, 288 in the 7.2 data) sat in
  the main chain: the next step waited for them, so the quest went back each time it got there.
  Snezhnaya Act I looped at 701139 this way (tested in the game on 2026-12-12). In the 3.7 data
  the next step never waits for such a branch, and the branch usually starts when the step
  before it fails. `quests/rollback_branch_derived.json` (made by
  `tools/rollback-branch-derive.py`, 255 steps) now does the same, with the 3.7 conditions where
  they exist. Server-side, the story walk now gets through all of Snezhnaya (Acts I to IV). Not
  yet tested in the game.
- *Collector of Anemo Sigils*: when a step waits for the player to enter an area, the player
  already stands inside it, and nothing happened until they walked out and back in: after
  talking to Marjorie the quest did not go on. Players already inside now count as entering.
  Not yet tested in the game.
- *Collector of Anemo Sigils*: the quest started at once, before Paimon pointed out Marjorie's
  stall. In 7.2 step 2050402 waits only for the step before it; the 3.7 data also waits for
  Paimon's remark (quest 31101). `quests/order_chain_3_7.json` restores that condition for this
  step only. Not yet tested in the game.
- Teleporting to the Spiral Abyss portal gave a server error: the portal point is not in the
  player's list of unlocked points, but the client offers it once the Abyss is open (open state
  1301). The server now allows that point when the Abyss is open. Not yet tested in the game.
- Snezhnaya Act I, 701104 "Help Paimon out of trouble": the step waits for a notify that no scene script
  sends, because the groups it uses are only generated spawn stubs. Such steps are now skipped
  with a chat message, like steps with missing scene scripts. Not yet tested in the game.
- Nod-Krai Act V stopped in *Ripples That Will Never Reach*: a derived rule started step 602633
  together with 602637, whose closing talk makes 602633 fail at once. The rule is gone, and the
  step starts after 602632 again, as in the 7.2 data.
- Talking to Hertha about the city reputation asked the server for the city's reputation with a
  request it did not know (26100 in 7.2), and the client waited for an answer. An empty
  reputation opened a blank page that could not be closed (tested 2026-12-12). The server now
  answers that the reputation is not open yet (retcode 7109): the page no longer opens and
  nothing freezes (tested 2026-12-12). The client shows no message for it, so the server writes
  "City reputation is not available on this server yet." in the chat. City reputation itself is
  still not implemented.
- Fontaine Act II stopped at 400223 "Find a way to get underwater": the hidden quest that
  unlocks diving (74668) never started, its start condition is lost in every data source. It now
  starts once the player has unlocked any Statue of The Seven in Fontaine, as public guides
  describe (`FontaineDivingSupport`). Server-side, the story walk now gets through all of
  Fontaine up to *Finale*. Not yet tested in the game.
- *The Kabukimono's Finale*: going from one quest domain straight into the next (dungeon 1170
  into 1171 at step 303113) failed with an unknown error, because the server refused to enter a
  domain from inside another. It is now allowed for the domain and entry point a running quest
  step waits for. Not yet tested in the game.
- *The Kabukimono's Finale* (*Inversion of Genesis*) stopped at step 303125, Fontaine Act I at
  400518 and 400618: a step waiting in the background for a later step, which only started once
  the waiting step was finished. The first step behind such a waiting step now starts as soon
  as it runs (`state_deadlock_derived.json`, 160 more steps). Existing saves pick it up at the
  next login. Server-side, the story walk now gets through *Inversion of Genesis* and Fontaine
  Act I. Tested in the game (2026-12-11): after the fix, *The Kabukimono's Finale* goes on with
  "Take a walk around the Grand Bazaar" and its talk.

### Added
- Nod-Krai (*Song of the Welkin Moon*): start rules for the Prelude and Acts I, III, V, VII and
  IX from public unlock requirements (`archon_act_starts.json`), and *Smoldering* now starts after
  *Flamelets* (`main_quest_handoffs.json`; the data names no next quest there). The other acts
  start on their own. Server-side, the story walk now gets through Act V and stops in Act VI at
  step 602731, which waits for a quest variable the client sets. Not yet tested in the game.
- Snezhnaya: start rules for Act I (Adventure Rank 18 and Prologue Act III) and Act III (after
  *Mistilteinn*), from public unlock requirements. The other acts start on their own.
  Not yet tested in the game.
- Start rules for Chapter IV Act VI (*Cold Case Commission*), Chapter V Act I (*Natlan! A New
  Adventure*) and chapter 1506 (*The Key That Unlocks Fate*), from public unlock requirements
  (`archon_act_starts.json`). The Natlan acts in between start on their own. Server-side, the
  story walk now gets through all of Natlan. Not yet tested in the game.
- The story walk can save its player and go on from there later (`GRASSCUTTER_STORY_SAVE`,
  `GRASSCUTTER_STORY_FROM=snapshot:<name>` and `prologue`; `StoryWalkSnapshot`). It keeps a
  journal of every finished step, in order and with how it finished.
- `docs/storywalk-archon.md`, `docs/storywalk-story.md`, `docs/storywalk-world.md`: every main
  quest with every step id in the order the walk played them, each marked as played, skipped
  (missing scene scripts), forced, repaired start condition or where the walk stops. Generated
  by `tools/storywalk-md.py`.

## v7.2.0-27 (2026-12-11)

### Added
- `logs/unhandled-packets.log`: requests from the client that the server has no handler for,
  each opcode once per login, with player, scene and the first bytes. When the game hangs
  waiting for an answer, the missing request is listed there.
- `logs/quest-trace.log`: every quest step that starts, finishes or fails, with player, main
  quest and step, in the order it happened. Leaving a dungeon rewinds steps in the database;
  this file keeps them.
- Archon Quest acts after Sumeru Act V start by the public unlock rules: the act before them
  finished and the Adventure Rank reached (`quests/archon_act_starts.json`). Their first step
  only waited for a lost condition, so the story stopped after Act V. Not yet tested in the game.
- `StoryWalkFromChapterTest`: the story walk from a later point. `GRASSCUTTER_STORY_FROM` names
  chapters whose main quests are marked finished first (`StoryChapterSeed`).
- `quest chapters <list>` (e.g. `quest chapters 1001-1306,2031 @4`) does the same for a test
  account: every main quest of the chapters is marked finished, without rewards, items or map
  unlocks. Not for a player's own account. It also opens Paimon, quest navigation and the
  tutorial hints, which the client opens itself during the prologue, and turns on gliding.
- Quests and domains whose server scene scripts are missing (`UnplayableQuests`,
  `SceneScriptIndex`). The scripts of newer scenes and groups are in no resource pack, so their
  people, gadgets and monsters never appear. Archon Quests, Story Quests and world quests that
  matter skip such a step as if it was done, with a chat message (1114 Archon Quest steps in 106
  main quests). 345 world quests that matter to nothing else are not offered. Domains without
  scene scripts cannot be entered (1220 of 2050 domain scenes; the 60 Artifact, Talent and
  Weapon domains with a built-in stand-in stay open). Rules and numbers in
  [story.md](docs/dev/quest-data-gaps.md#missing-scene-scripts); every step, world quest and domain with id
  and reason in [unplayable-quests.md](https://github.com/propanisen/Grasscutter/wiki/Unplayable-quests), made by
  `UnplayableQuestsExportTest` and `tools/unplayable-quests-md.py`. Tested in the game through
  *Caribert* and with an Artifact domain.

### Fixed
- *Caribert*, "Check out the situation outside" (800921): the step waits for the two Hilichurls
  of group 133302728, but nothing loaded that group; the step loads it now
  (`quests/restored_execs_manual.json`). Tested in the game.
- `prop … @uid` named the account id instead of the player's UID in its answer.
- Start conditions from the 5.0 and 6.5 data that are only a filler (`QUEST_COND_UNKNOWN [0, 0]`)
  are no longer put in. Nothing fulfils them, so *Caribert* stopped after its first step; the
  steps keep their 7.2 condition now.
- Steps that finish when a later step runs, while that later step waits for them to finish, start
  together (`quests/state_deadlock_derived.json`, 15 steps). *Inversion of Genesis* stopped at its
  first step this way. Derived from the data, not yet tested in the game.
- Where the 7.2 data leaves out steps in the middle of a quest, the step after the gap waits for
  the step before it (`quests/order_gap_derived.json`, 589 steps in 302 main quests). Fontaine
  Act I stopped after step 400428 this way. Derived from the order of the steps, not yet tested
  in the game.
- Scripts can remove monsters and gadgets of another group with `KillGroupEntity` again. In
  the Fatui hideout ("Chasing Shadows") the waypoint markers of finished rooms stayed and kept
  pointing at them.

## v7.2.0-26 (2026-12-10)

### Added
- On PC, "Register now" and "Forgot password" open the account page when the game is started
  with [GCLauncher](https://github.com/propanisen/GCLauncher) 0.5.1 or newer. The launcher routes
  the game's built-in browser to the server; the server answers `/login-platform/index.html`
  with the account page.

### Changed
- "Register now" is shown on PC again.
- The account page scales up its text in wide windows such as the PC game's browser.

## v7.2.0-25 (2026-12-10)

### Added
- On Android, "Register now" and "Forgot password" in the login window open the account page
  instead of an empty answer.
- The account page is in 15 languages. It follows the device language, `?lang=` in the address
  picks one, other languages fall back to English.

### Changed
- The PC login window no longer shows "Register now": it opened HoYoverse's own page, which
  cannot create an account here. Android keeps the button, it opens the account page.
  "Forgot password" on PC cannot be turned off for now: the game asks HoYoverse directly
  whether to show it. It still opens the official page.
- The log names each login-config request once with its query and client.

## v7.2.0-24 (2026-12-09)

### Added
- Account page at `http://<server>:8088/account`: players create their account and change its
  password in the browser, on PC or phone, without the server console. In English and German.
  An address can create at most three accounts per hour. `account.webRegistration` turns it off.
- The log names every unknown web request path once, so new client requests are easy to find.

### Changed
- The Android download mirror guide and scripts work with any server, Linux or Windows, not only
  a Proxmox container. `mirror_res.py` takes the mirror folder as second argument.
- The login window no longer offers Facebook and Twitter sign-in on PC and Android: they cannot
  work on a private server.

### Fixed
- Android login window showing raw text keys such as `combo_account_ensure_logout`: its newer SDK
  asks for language files like `de-de.json`, which now fall back to the bundled `de.json`.

## v7.2.0-23 (2026-12-08)

### Added
- Android 7.2 support: the `OSRELAndroid7.2.0` region file with the client's real resource and data
  versions. Login, the game download and playing were tested on a phone with an app built by
  [Grasscutter-Android](https://github.com/propanisen/Grasscutter-Android).
- `tools/android-mirror-7.2.0`: a guide and scripts for a local download mirror of the Android 7.2
  client. Graphics, voices and videos (76.3 GB) are downloaded from the official server and
  checked file by file; the game data is copied from a Waydroid client. The guide shows which
  file goes into which folder when setting up a new container.
- `http.mirrorPath` in config.json serves that mirror at `/mirror`, and the Android 7.2 region
  file points the client's downloads there.

### Fixed
- Login from the Android 7.2 client: the password it encrypts with the public half of
  `SigningKey.der` is now decrypted instead of failing with "RSA decryption failed".
- Android download stopping with error -9011: the region file now names the mirror's silence data
  list, which lists the silence file the APK ships instead of a newer one the mirror does not have.

## v7.2.0-22 (2026-12-06)

### Added
- The oculus achievements of each region: they come with the Statue of The Seven's level 10, and
  the server now grants them on the level-up and catches up on the next login for statues
  levelled before.

- `/gm oculus offer` offers the oculi in the bag to the Statue of The Seven of the current region,
  as the statue's menu does. The 7.2 statue menu shows only the healing, without the offering.

### Fixed
- The World Level rose with the Adventure Rank alone. As the game's guide says, at Adventure Rank
  25, 35, 45, 50 and 58 it now waits for that rank's Ascension Quest (25001, 25005, 25009, 25011,
  25015). Saves above what their quests allow go down at the next login. A World Level lowered
  with `setprop wl` stays until a higher one is unlocked.
- A defeated quest boss came back when its group loaded again, such as the Eye of the Storm next
  to the Statue of The Seven near Mondstadt after quest 373. Monsters of a suite marked
  `ban_refresh` now stay defeated.
- A level-up showed a huge Adventure EXP gain such as +4294963571 once; the real EXP was right.
  The notice now shows the EXP actually gained.

### Changed
- The Chronicle banner costs Intertwined Fates, bought with Primogems, as event banners do in the
  game, instead of 1 Mora per wish.

## v7.2.0-21 (2026-12-06)

### Added
- `/gm` for every player, no permission needed: `/gm help` lists what a player can do on the
  server, `/gm oculus status` shows the oculi collected per region, and
  `/gm oculus collect <region|all>` collects every oculus of a region at once. They disappear from
  the map, do not come back, and go into the bag. The server's chat message at login and the
  first welcome mail point to `/gm help`.
- Banner rotation: with `server.game.gameOptions.bannerRotation.enabled`, the event banners of
  every version from 1.0 on (`Banners.rotation.json`) replace the Chronicle banner and run one
  after another, a new one every `weeks` weeks from `start`, starting with Venti, the same for
  every player, and start over after the last. The standard and beginner banners stay. The
  Chronicle banner remains the default. With `start` left empty it begins on the day
  the server first runs with it, so a server set up later still starts with the first banner. See
  [docs/setup.md](docs/setup.md#wish-banners).

### Fixed
- Collected oculi of the later regions (Natlan, Nod-Krai and others, whose oculus is the gadget
  itself and not a gather point) could come back when their group loaded again.
- Oculi are no longer multiplied by `rates.rewards`: one oculus on the map is one oculus in the
  bag.

### Changed
- The docs say what the reward multiplier does to experience: Adventure EXP, Companionship EXP and
  the character and weapon EXP materials are multiplied too.

## v7.2.0-20 (2026-12-06)

### Added
- A second welcome mail with 100,000 Genesis Crystals, so new players can buy outfits in the
  shop, which has no other way to get them. More welcome mails can be added, or this one removed,
  with `server.game.joinOptions.extraWelcomeMails` in `config.json`.
- [docs/differences.md](docs/differences.md): everything this server does differently from the
  official game on purpose, such as the reward multiplier, the welcome mails and the wish banner,
  with the setting for each.

## v7.2.0-19 (2026-12-06)

### Fixed
- Viewpoints work: looking at one answers the client, adds the view to the archive and removes
  the viewpoint, which does not come back once seen. The archive lists the viewpoints seen so far
  after a login. Before, the server ignored viewpoints,
  so nothing happened when looking at one.
- The server now grants the achievements the client never reports: finished quests and quest
  lines, revealed map regions, unlocked waypoints and opened world chests. Quest, region and
  waypoint achievements also catch up on the next login for progress made earlier. Chests count
  from now on, as the server has no record of which region past chests were in.

### Changed
- The README is short now: what works and what does not as a table, a quick start, and links.
  The details moved to `docs/`: [status.md](docs/status.md) lists every part of the game as works,
  in part, broken or not tested yet; [story.md](docs/story.md) has the story progress, both played
  and from the story walk; [setup.md](docs/setup.md) has the full install guide and all settings.
  Technical notes moved to [docs/dev/](docs/dev/README.md) with an index. The empty feature
  tracker taken over from the original project (`docs/features/`) is removed.

## v7.2.0-18 (2026-12-06)

### Fixed
- Regions now also count a player who flew through them between two position updates. A fast
  glide through wind rings crossed the 5 m checkpoints of Amber's flight exam ("Der Flugschein")
  between updates, so only the first checkpoint registered and the exam timed out. Jumps over
  80 m, such as teleports, are not counted.

## v7.2.0-17 (2026-12-06)

### Fixed
- Battle Pass field numbers checked against a full dump of the 7.2 client protocol
  ([capyb2222/genshin-protocol](https://github.com/capyb2222/genshin-protocol), OSRELWin7.2.0).
  The "viewed" response carried the schedule on field 10 instead of 15, the level purchase
  response had its retcode on 4 instead of 12, and the paid flags, one schedule flag, the reward
  plan response and two product fields were on placeholder numbers. All other Battle Pass
  packets already matched.
- 166 more fields that sat on placeholder numbers (20000 and up, never read by the client) now
  use their 7.2 numbers from the same dump, where exactly one free field of the same type was
  left in the message. Among them: the Epitomized Path flag of wishes, the finish time of
  processing queues, avatar weapon lists in scene and team updates, the weapon skin timestamp,
  daily domain entries, offering details and many event and domain settlement fields.

### Added
- Test switch `battlepass planmode 0|1|2` for the reward plan options of the 7.2 Battle Pass:
  0 sends 0 in their second number, 1 sends each option's plan, 2 sends the five-option layout
  of the 7.1 code.

### Removed
- The `battlepass variant` test switch; the 7.2 dump settles the field numbers it tried.

### Added
- `gameOptions.battlePassEnabled`: `false` keeps the Battle Pass locked, so it disappears from
  the Paimon menu at the next login. The 7.2 Battle Pass window cannot be closed again once open.
- The README lists the Paimon menu icon IDs for `server.dispatch.hiddenMenuIcons` in the 7.2
  client, e.g. 3 for the Battle Pass and 7, 8, 9 and 38 for the community, highlights, feedback
  and survey buttons.

## v7.2.0-16 (2026-12-06)

### Fixed

- Interlude Chapter Act III, *The Unexpected Guest*, no longer stops before its first scene.
  Step 101907 checks the requirements of the act and has no finish condition of its own, so the
  next step waited for it forever. Such a step now counts as done as soon as it starts.
- The Battle Pass no longer runs out. Its season was fixed to end on 2026-11-29, after which the
  game showed an empty pass. Seasons of six weeks now follow each other, and each new season
  starts the pass over from level 0, as in the game.
- The Battle Pass window no longer freezes. The server could not answer the client's "viewed"
  request because the 7.2 number of the answer was unknown; it is taken from LunaGC 7.2, as is
  the answer to buying levels.
- The Battle Pass sends the newest schedule of the 7.2 data (7100) and its reward plans with the
  field numbers that LunaGC 7.2 uses. Only the selected reward plan is flagged, and the weekly
  Battle Pass points use field 14, which the 7.2 client shows as "EP limit this week".
- Test switches for the 7.2 Battle Pass window: `battlepass variant <0-2>` places the two
  schedule fields with unknown numbers on 7 and 8 in either order, and
  `battlepass planflags all|selected` flags every reward plan or only the chosen one. They reset
  when the server restarts.
- Web pages in the game, such as the feedback page, no longer show "internal server error". The
  server refused every request for a web page key.

### Added

- `rates.battlePassFree` and `rates.battlePassPaid` in `config.json`: their own reward
  multiplier for the free and the paid Battle Pass track, e.g. 4 and 8. 0 uses `rates.rewards`.
- `gameOptions.battlePassPaidForAll`: every player has the paid Battle Pass track without buying
  it, since this server has no shop to buy it in.
- A feedback page at `/feedback`, which the game opens from its feedback button instead of the
  official support page. The community button opens this project on GitHub in the browser
  instead of HoYoLAB (`server.dispatch.communityUrl`). It thanks the player and gives the GitHub address to open in a browser.
  `server.dispatch.feedbackUrl` in `config.json` can point the button elsewhere.

## v7.2.0-15 (2026-12-06)

### Added

- Server update of 2026-12-06:
  - The 7.2 Stygian Onslaught challenge with its bosses and matchmaking.
  - Quests that change the weather of an area and quests that count with daily-task values.
  - Phlogiston in Natlan refills at unlocked Teleport Waypoints and Statues of The Seven.
  - A larger inventory, and `give all` gives every item.

### Fixed

- Server update of 2026-12-06:
  - Missing Teleport Waypoint icons are back, and the underground map of the Chasm is no
    longer covered by fog.
  - Leaving the Serenitea Pot, saving furniture and showing the first layout work again.
  - Claiming Ley Line Blossoms with Condensed Resin uses the right multiplier.
  - The ingredient processing queue works again.
  - New characters no longer get a starting weapon they cannot use.
  - Scene groups that reload themselves no longer loop.

### Changed

- The reward multiplier also covers offering levels (Frostbearing Tree, Sacred Sakura and the
  like), event rewards, tutorial rewards and Battle Pass rewards. It is no longer capped at the
  stack limit of the game data, only at the inventory limit in `config.json`.

## v7.2.0-14 (2026-12-06)

### Added

- A reward multiplier, `server.game.gameOptions.rates.rewards` in `config.json` (default 1). With
  4 or 8, quest, chest, drop, gathering, achievement, Adventure Rank, commission and expedition
  rewards give 4 or 8 times as much: Mora, Primogems, experience (including Adventure EXP from
  chests) and materials. Quest items, keys, Resin, characters, weapons and artifacts keep their
  count, so quests that count items still work. Purchases, crafting, mail and `give` are not
  multiplied.

## v7.2.0-13 (2026-12-05)

### Fixed

- **Quests no longer wait for a talk the game never offers.** Some steps finish on a talk that the
  client only offers while a later step runs, but in the 7.2 data that later step only started
  once the first one was finished. "Kaeya's Problem" stopped at "Go to the Adventurers' Guild"
  this way: Cyrus had nothing to say. For the 241 main quests with such a stop, steps that wait
  for the step before them get their start condition from the 6.5 data back (1752 steps).
- **Quest steps spawn their chests, monsters and NPCs again.** In the 7.2 data 4478 quest steps
  lost the actions they run when they start, finish or fail, while the 6.5 data still has them.
  These actions put out what a step needs: in "Secret Pirate Treasure" (Kaeya's Story Quest) the
  chest with the riddle never appeared. Empty action lists get their 6.5 actions back; lists the
  7.2 data fills are kept, and a list is only taken whole when the server runs every action in it.
- **The same talk stop in quests the 6.5 data cannot fix.** In 131 more main quests, mostly newer
  world quests and commissions, the step whose talk is needed now starts as soon as the step that
  needs it runs. This rule is derived, not game data; where the 6.5 data has such steps, they
  start the same way.
- **Corrected start conditions also reach existing saves.** A step was only checked when a step it
  waits for changed state, so a step whose condition was corrected stayed unstarted where that
  change lay in the past. Logging in now checks the waiting steps of running quests again.
- Building doors that the game data opens from the start are sent to the client as unlocked.
  The door of the Knights of Favonius headquarters still shows no way in; that is not solved
  yet.
- v7.2.0-12 named the step it fixed as Kaeya's Story Quest; it was a step of Lisa's Story Quest
  inside the Knights of Favonius headquarters.

### Removed

- Old audit notes and issue lists in `docs/` that described fixed problems or older game
  versions.

## v7.2.0-12 (2026-12-05)

### Fixed

- **Quest chains no longer stop behind steps the game does not use any more.** The 7.2 data
  starts most steps when the step listed before them is finished. Where that step is one the game
  dropped (in the 5.0 data it waits for quest 99902, which never starts, and nothing finishes
  it), the chain stopped for good. 30 steps after such dropped steps, and the branches right
  behind them, get their 5.0 start condition back, and 212 dropped steps no longer start, as in the
  5.0 data. Among them are Kokomi's Story
  Quest and the Chasm quests, which Interlude Act III waits for.

- **Start conditions on quest variables are read from the current value.** A step that needs a
  variable to still be at its default, such as the Chasm step 7104430, never started, because only
  a change of the variable was checked.

- **Kaeya's Story Quest no longer stops at "Go to the Adventurers' Guild".** A step that waits
  for the player to enter a region lost that region when the server restarted or when its scene
  emptied, so entering it did nothing. Such regions are now put back whenever a player enters the
  scene.
- **Interlude Act III can start.** Its start also waits for an old event to be over; that was only
  checked when the event ended, which never happens again. It is now read from the current state.

### Added

- **Quests that start when you walk into an area.** The start condition "player enters a region"
  now works; 78 quest steps that need it, mostly Sumeru world quests, get it back from the 5.0
  data.
- The story walk unlocks Story Quests with a Story Key once the quests they ask for are done, and
  talks to NPCs that start quests, as a player would.

## v7.2.0-11 (2026-12-05)

### Fixed

- **Sumeru no longer loops back in "Further Observation".** After step 300107 the next step
  300105 started and failed at once on the very change that started it, so the quest went back to
  300104 every time. Running steps now see a quest's state change before the steps it starts
  begin.
- **"Jnagarbha Day" no longer fails in the Sumeru Archon Quest.** Step 302231 fails when the scene
  script sends "220162002" again, but the notice that finished the step before still counted, so
  the next notice failed it. Script notices now fail a step only when they arrive while it runs.
  In the story walk, the whole Sumeru Archon Quest (chapters 3000 to 3028) now runs through.

## v7.2.0-10 (2026-12-05)

### Fixed

- **434 more quest steps that could never start now start**, from the quest table of a newer
  community resource pack ("6.5.0 GC"), where the 3.7 and 5.0 data did not have them.

## v7.2.0-9 (2026-12-05)

### Fixed

- **About 2250 quest steps that could never start now start.** The 7.2 data lost their start
  conditions; the game 5.0 data still has them, and the server now puts them back where the 3.7
  data did not. Among them are the Serenitea Pot quest, many world quests, and most Archon Quests
  from Sumeru on: Sumeru now begins after Interlude Act II.

## v7.2.0-8 (2026-12-05)

### Changed

- **Birthday letters of the characters after 3.4 carry their real gifts**, e.g. Furina's
  "Pour la Justice" or Neuvillette's Pluie Lotus, for the 33 characters whose gift lists are known.
  The original letter texts of these characters are not available, so Paimon still writes these
  letters.

## v7.2.0-7 (2026-12-04)

### Fixed

- **Handing items to an NPC where you pick what to give did nothing**, e.g. the gift in
  *In the Name of the Resistance* (Chapter II Act III). The server only knew hand-ins of fixed
  items; 255 hand-ins in the game let the player pick one item of a group, and the story goes on
  depending on the pick. The automatic story walk now gets through all of Chapter II Act III.

## v7.2.0-6 (2026-12-04)

### Added

- **Character birthday letters.** On a character's birthday every player gets their letter with
  a small gift: the original letters of the characters up to 3.4, and a short letter from Paimon
  for every character released after that, up to 7.2. They are in `data/BirthdayLetters.json`;
  `birthdayMail.characterLetters` in `config.json` turns them off.
- **A welcome gift.** The welcome mail now comes with 1,000,000 Primogems and 10,000,000 Mora.
  Servers that keep the welcome mail in `config.json` need to add the items there.

## v7.2.0-5 (2026-12-04)

### Changed

- New welcome mail from propani about the server, how to report bugs and the release-notes mail.
  Servers that keep the welcome mail in `config.json` need to change it there.

## v7.2.0-4 (2026-12-03)

### Fixed

- **The mailbox never finished loading** ("receiving mail"). The 7.2 numbers of the two page fields
  of the mail list are not known, so the client never saw "page 1 of 1". The server now sends 1
  under every number those fields can have.

### Added

- **Release notes in the mailbox.** The in-game announcements board does not load with 7.2
  clients, so every player gets one mail per release with its notes from this changelog, which the
  build puts into the jar, and a link to the release on GitHub.

### Changed

- The watermark in the bottom right corner now reads `Grasscutter 7.2.0 | UID: 2` in the client's
  own white style, instead of a pink `Grasscutter_7.2.0 | 2`.
- The welcome mail links to this repository instead of the original Grasscutter.

## v7.2.0-3 (2026-12-03)

### Fixed

- **After dying, pressing OK on the revive notice did nothing** and the player stayed at 0 HP. The
  7.2 number of the revive request was not known, so the server never saw it. It is 21369: the
  client sends it once, right after the notice is confirmed.
- The in-game welcome banner still showed the old server name; it now says Grasscutter 7.2.0. The
  rename missed it because every letter carries its own colour tag.

### Changed

- The Paimon menu icons the client hides are now set in `config.json`
  (`server.dispatch.hiddenMenuIcons`, default `[40, 41, 42]`) and read on every login, so
  `reload config` applies a change without a restart.
- The notice that the server was updated since your last visit is now a chat message from the
  server. It was a message box whose title and button the client always shows in Chinese.

## v7.2.0-2 (2026-12-03)

### Fixed

- **The story stopped after Inazuma Act I.** Act II waits for the first chapters of Ayaka's and
  Yoimiya's Story Quests, which the game hands out for free once Act I is done. In the 7.2 data
  their first quest waits for "quest 0", so nothing started them. When a step waits for the end of
  such a free Story Quest chapter, the server now starts that chapter
  (`RequiredStoryChapterSupport`). Chapters that need a Story Key are left to the player.
- **Quest steps failed the moment they started.** A fail condition "quest X reached state Y" was
  read as a live state, so a step failed at once when X had reached that state before the step
  began. The 7.2 data has 285 such steps, 69 of them in Archon Quests; in Ayaka's Story Quest this
  stopped the chapter. These conditions now fail a step only when X changes while the step runs.

- **Quests stopped at steps whose start condition was lost.** In the 7.2 data, 657 steps in the
  middle of a quest start when "quest 0" is finished, which never happens. For 188 of them the
  server now uses the condition from the game 3.7 data, where it was still intact
  (`RestoredAcceptConditions`). A step is only changed while it still waits for quest 0, and only
  where the old condition fits the 7.2 quest: same main quest, the steps it names still exist and
  come earlier. Ayaka's Story Quest *Woven Wishes* now goes on after "Go to the scene of the
  incident", and Inazuma Act II starts after it.

### Added

- **Automatic story walk.** `StoryWalkTest` creates a new player with the real resource pack and
  plays every quest step the way the client reports it, then writes how far the story got to
  `build/story-walk.txt`. It needs MongoDB and the resources, so it only runs with
  `GRASSCUTTER_STORY_TEST=1`. It now gets through the Prologue, Chapter I, Amber's, Razor's,
  Yoimiya's and Ayaka's Story Quests and Inazuma Acts I and II (about 860 steps in 101 main quests),
  and stops in Act III where items are handed to an NPC, which it cannot do.
- README sections on [GCLauncher](https://github.com/propanisen/GCLauncher) and on story progress.

## v7.2.0-1 (2026-12-03)

First release of this project.

### Fixed

- **Logging in again after playing failed.** The client showed an error and returned to the login
  screen; the server logged `Loading quests for uid … failed` with `No suitable constructor found`.
  Saved data of `QuestGroupSuite`, `BargainRecord`, `ItemGiveRecord`, `CityInfoData` and
  `MusicGameBeatmap` could not be loaded because these types had no no-args constructor. All
  persisted types have one now, and `MorphiaEntityScanTest` checks every `@Entity` class so this
  cannot come back unnoticed.

### Changed

- Renamed to Grasscutter 7.2.0: welcome message, welcome mail, server account, console prompt
  (`grasscutter>`), web console and the in-game UID watermark. An existing `config.json` keeps its
  own welcome texts; change them there if you want the new ones.
- The internal loot namespace is now `grasscutter.loot`. Reward files that still use
  `astaps.loot` keep working.
- Releases are a zip with the jar, `data/`, start scripts and licences, plus the jar on its own.

### Removed

- Docker files and the Chinese READMEs.
