# Story progress

> [!WARNING]
> **Not all of the story can be played.** Up to Sumeru Act V nearly every step works. From
> *Caribert* and Fontaine on, parts of the story cannot work on this server: the scene scripts
> they need exist only on the official servers. See [why](#why-some-steps-are-skipped).

How far the story gets on this server. Everything else is in [status.md](status.md).

Last updated: 2026-12-26.

<!-- GCLauncher reads the next line; keep the words "Main story works up to" and the bold name. -->
Main story works up to: **The Fond Farewell**, Chapter I, Act III (Liyue).

## Played in the game

Played from a new account, now at Adventure Rank 55:

| Part | State |
| --- | --- |
| Prologue, Acts I to III | ✅ Finished, with the workarounds below. |
| Chapter I, Act I (Liyue) | ✅ Finished. |
| Chapter I, Act II (Liyue) | ✅ Finished. |
| Chapter I, Act III (Liyue) | ✅ Finished, from *The Floating Palace* to *The Fond Farewell*, including the fight with the three Guizhong Ballistas in *Turning Point*. |
| Story Quests and side quests | ✅ Eighteen finished, see the list below. |
| *Caribert* (after Sumeru) | 🟡 Runs on a test account, with skipped steps. |
| Snezhnaya Act I | 🟡 The start was tried on a test account. |
| Nod-Krai Act VI | 🟡 On a test account up to *The Night the Moon Returns Home*, steps 602703/602704 (Columbina): entering the night version of Nasha Town works. |

Finished Story Quests and side quests: *Kaeya's Troubles*, *Kaeya's Gain*,
*Mystery of the Arcadian Ruins*, *License to Glide*, *Glide With the Wind*, *Outrider Style*,
*Mondstadt Glider*, *They Call Him Raptor*, *Collector of Anemo Sigils*, *In the Aftermath*,
*Ministry Missions*, *The Secret of Nantianmen*, *An Ode to Yonder City*,
*A Teapot to Call Home: Part I*, *A Teapot to Call Home: Part II*, *Idle Teapot Talk*,
*Exploding Population* and *Cooking Showdown* (Xiangling).

Problems found on the way and fixed are in the [changelog](../CHANGELOG.md). The technical
details are in [dev/story-playtest.md](dev/story-playtest.md).

## Known problems

**Seals in Stormterror's Lair** (Prologue Act III). Bring the lights straight to the seal.
- If you walk far away first, the lights are lost. Teleport away and back, or log in again.
- The lights keep flying around you for a while after the seal took them.
- The seal battle shows no timer.

**Defeat Dvalin** (Prologue Act III). Climbing onto him does not work in the story fight.
- Shoot the weak spot with a bow instead, for example with the trial Venti.
- In his weekly boss domain, climbing works.

**Rex Lapis' body after Liyue Act III.** It still lies on Yujing Terrace after *The Fond Farewell*.
The game shows it by itself: no server script or scene tag places it there.

If a quest gets stuck for you, please open an issue with its name and the step it shows.

## Chapter by chapter

An automatic test, the *story walk*, plays every quest step on the server. It cannot see fights
or what the client shows, so "complete" here does not mean "tested in the game". "Complete" also
counts skipped steps: the walk reaches the end, but those parts are not played.

Every chapter from Mondstadt to Snezhnaya, as far as the 7.3 data goes (Snezhnaya Act VIII),
is complete in the story walk.

| Chapter | Story walk |
| --- | --- |
| Prologue (Mondstadt) | complete |
| Chapter I (Liyue) | complete |
| Chapter II (Inazuma) | complete |
| Interlude chapters | complete |
| Chapter III (Sumeru), with *Caribert* and *Inversion of Genesis* | complete |
| Chapter IV (Fontaine) | complete |
| Chapter V (Natlan) | complete, many steps skipped |
| Nod-Krai, Prelude to Act V | complete |
| Nod-Krai Acts VI to X | complete, 16 steps skipped (entering a scene, quest variables set by the client) |
| Snezhnaya, Acts I to IV | complete |
| Snezhnaya, Acts V to VIII (7.2 and 7.3) | complete, 23 steps skipped; start conditions derived, see below |
| Story Quests of Amber, Razor, Yoimiya and Ayaka | complete |

The 7.3 game data has no start conditions for the quest steps new in 7.2 and 7.3, and the quest
table has no finish conditions for them either. The server takes the finish conditions from the
per-quest files and starts each step once the steps before it in order are finished, as in the
7.2 data. Whether the game plays them in that order is not yet tested.

## Why some steps are skipped

Newer quests need scene scripts that only exist on the official servers. Without them, people,
enemies or whole rooms are missing. No resource pack has them, and newer game data does not
bring them: the game itself never contains these scripts.

Archon Quest steps that cannot work, by part (scan of the data, not checked one by one in game):

| Part | Steps that cannot work |
| --- | --- |
| Prologue to Sumeru Act V | 1 hidden step |
| *Inversion of Genesis* | 3 of 69 |
| *Caribert* | 83 of 101 |
| Fontaine | 137 of 458 |
| Natlan | 234 of 531 |
| Nod-Krai (*Where the Moon Rises* and after) | 304 of 863 |
| Snezhnaya (*Into the Wind, Into the Frigid North* and after) | 198 of 365 |

What this means when you play:

- The server skips such a step and says so in the chat. The story goes on without that part.
- Broken world quests that nothing else depends on are not offered.
- Domains without scripts cannot be entered.

## More detail

| Page | Content |
| --- | --- |
| [Unplayable quests](https://github.com/propanisen/Grasscutter/wiki/Unplayable-quests) | Every skipped step, quest and domain, with the reason. |
| [Story walk Archon Quests](https://github.com/propanisen/Grasscutter/wiki/Story-walk-Archon-Quests) | Archon Quests, step by step. |
| [Story walk Story Quests](https://github.com/propanisen/Grasscutter/wiki/Story-walk-Story-Quests) | Story Quests, step by step. |
| [Story walk world quests](https://github.com/propanisen/Grasscutter/wiki/Story-walk-world-quests) | World quests, step by step. |
| [dev/story-walk.md](dev/story-walk.md) | How the story walk works, results by act. |
| [dev/quest-data-gaps.md](dev/quest-data-gaps.md) | What is missing in the game data and how the server repairs it. |
