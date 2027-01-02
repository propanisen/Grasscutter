# Gaps in the quest data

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
- **Steps that wait for each other.** Some steps only wait in the background until a later step
  of the same quest is done, while the steps in between only start once the waiting step is
  finished. Neither side can move. *The Kabukimono's Finale* stopped at 303125, which waits for
  303103, behind 303102, 303123 and 303124, and 303102 waited for 303125; Fontaine Act I
  stopped at 400518 and 400618 the same way. Where the waiting step cannot finish any other way,
  the first step behind it starts as soon as the waiting step runs
  (`state_deadlock_derived.json`, 175 steps, derived from the data, not taken from game data).
  Tested in the game for *The Kabukimono's Finale* (2026-12-11): 303102 starts and its talk
  with the merchant plays.
- **Retry branches.** Some steps roll their quest back to an earlier step when they finish:
  they are played when the step before them fails, for example when the player leaves the area.
  The 7.2 data chains them like every other step, so the next step waited for them and the quest
  went back each time it got there. Snezhnaya Act I looped at 701139 "Go with Paimon" this way
  (seen in the game on 2026-12-12). In the 3.7 data the next step never waits for such a branch.
  The next step now waits for the step before the branch, and the branch starts when that step
  fails; where the 3.7 data has both steps, its conditions are used
  (`rollback_branch_derived.json`, 255 steps, made by `tools/rollback-branch-derive.py`). Not yet
  tested in the game.
- **Diving in Fontaine.** *When All Return to the Waters* waits at 400223 "Find a way to get
  underwater" for the hidden world quest 74668, which sets the player able to dive. Its first
  step has only the "quest 0" placeholder as start condition and never started. Public guides
  for 4.0 say diving unlocks by attuning to any Statue of The Seven in Fontaine, with no quest
  needed, and the step itself finishes on exactly those eight statues. So the server starts 74668
  as soon as one of them is unlocked, also for players who unlocked one earlier
  (`FontaineDivingSupport`). Not yet tested in the game.
- **Missing quest actions.** The 7.2 data lost the actions of about 4500 steps that spawn
  chests, monsters or NPCs. They are put back from the 6.5 data (`restored_execs_6_5.json`).
  A step that was already running before an update does not run them again.

## Missing scene scripts

The biggest gap after Sumeru Act V cannot be fixed from data. A game server needs a script for
every scene and every group of people, monsters, gadgets and triggers in it (`Scripts/Scene/`).
These scripts run only on the official servers and never ship with the game client. All community
resource packs carry scripts that leaked from older server builds; for newer content there are
none. A scene without its block scripts loads empty, a group without its script never appears.
The quest then waits for a person, a sphere or a domain that is not there. *Caribert* stopped
this way in the game (2026-12-11): the sphere of step 800911 belongs to group 133302739, which
has no script.

The server counts a quest step as unplayable when it must enter or finish a domain whose scene
has no block script, when its guide points into a scene other than the open world without block
scripts, when it must clear the monsters of a group without a script, when it waits for a signal
from a group of its own quest that has no script or that no script sends at all, or when its
actions address a group without a script that the step needs. Three kinds of steps do not need it
(since v7.3.0-19): a talk, because the client places the people of a quest and starts the talk
itself; a step whose own script exists, when the missing group only follows after it; and a step
with a marker, because the server sends the missing signal when the player arrives there. The
marker can be a position, a named point of the scene or a thing with its position. When one of
several finish conditions is enough, the step only counts if none of them can be met; waiting for a step that only starts after this one
does not count as a way to finish. A step that only waits for a cutscene counts too when every
step after it is set in a scene or domain without scripts: the cutscene leads there (Caribert
800909 and 801018 lead into the empty house, 801214 into the cavern). Numbers for the 7.2 data with
the scripts of the resource pack this
server runs with:

| Quest type | Main quests | with unplayable steps | unplayable steps |
| --- | --- | --- | --- |
| Archon Quests | 303 | 106 | 1114 |
| Story Quests | 467 | 102 | 684 |
| World quests | 3118 | 470 | 1826 |
| Event quests | 274 | 75 | 490 |

Archon Quests by act (main quests with unplayable steps, unplayable steps of all steps):

| Archon Quests | Main quests | Steps |
| --- | --- | --- |
| The acts of the [story walk](story-walk.md), up to Sumeru Act V | 1 (*Jnagarbha Day*: one hidden step) | 1 |
| *Inversion of Genesis* | 1 of 5 | 3 of 69 |
| *Caribert* | 4 of 4 | 83 of 101 |
| Fontaine (from *Soloist's Prologue*) | 20 of 29 | 137 of 458 |
| Natlan (from *Natlan! A New Adventure*) | 23 of 33 | 234 of 531 |
| *Where the Moon Rises* and after | 26 of 39 | 304 of 863 |
| *Into the Wind, Into the Frigid North* and after | 15 of 22 | 198 of 365 |
| *Where Flowers Awaken*, *Ancient Shadows Re-Emerge* | 4 of 4 | 61 of 82 |
| *The Key That Unlocks Fate*, *A Space and Time Without You* | 2 of 3 | 12 of 46 |
| *Memories That Should Not Exist*, *World-Order Narration* | 2 of 2 | 17 of 30 |
| Chapter 1004 (Mondstadt, from AR 40): *Crimes One and Two*, *The Hunger of Many*, *The Gardener* | 8 of 9 | 64 of 97 |

Every skipped step, every world quest that is not offered and every domain that cannot be
entered, with ids, names and reasons: [unplayable-quests.md](https://github.com/propanisen/Grasscutter/wiki/Unplayable-quests).

What the server does with them (`UnplayableQuests`):

- **Archon Quests, Story Quests and world quests that matter** skip an unplayable step as soon
  as it starts, as if the player had just done it, and the chat says which step was skipped and
  why. The story goes on, but the skipped parts (talks, cutscenes, fights, domains) are not
  played. Steps that were already running are skipped at the next login.
- **Steps in `Server/quest_skips.json`** of the resource pack are skipped the same way. Their scripts
  are there, but they could not be finished in the game yet. Take a step out to play it again.
- **World quests that matter to nothing else are not offered.** A broken world quest stays if
  another quest waits for it, if it unlocks something (an area, a waypoint, an open state,
  gliding) or if its reward holds a weapon, namecard, gadget, furnishing blueprint, outfit or
  character. Of the 470 broken world quests, 125 stay and 345 are not offered. `quest add` still
  adds them.
- **Domains without scene scripts cannot be entered.** The chat says why. Of 2050 domain scenes,
  778 have block scripts and 1220 cannot be entered. 60 Artifact, Talent and Weapon domains
  have a built-in stand-in (`MissingDomainFallbackManager`) and stay open. For 56 of them the
  group scripts the stand-in needs are missing too: you can enter, but there is no starter key.

| Domains | Scenes | with scripts | stand-in | cannot be entered |
| --- | --- | --- | --- | --- |
| Trounce domains | 16 | 16 | 0 | 0 |
| Artifact domains | 98 | 62 | 32 | 4 |
| Talent domains | 32 | 16 | 12 | 4 |
| Weapon domains | 32 | 20 | 8 | 4 |
| Story domains | 219 | 95 | 0 | 124 |
| Combat domains | 148 | 110 | 0 | 38 |
| Event domains | 161 | 76 | 0 | 85 |

The Spiral Abyss uses its own entry and is not blocked; 166 of its 429 chamber scenes have
scripts. All numbers come from a scan of the resources and are not checked in the game one by
one. With newer scripts in `Scripts/Scene/` the server picks them up after a restart, and the
steps and domains become playable again.

The walk fires talks directly and does not check when the game would offer them, so it cannot
find talks that never appear. Steps that need a quest item the player picks up in the world
also stay waiting in the walk.
