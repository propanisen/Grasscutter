# Story progress

How far the story gets on this server is checked in two ways: by playing in the game, and by an
automatic story walk on the server. The overview of all other parts of the game is in
[status.md](status.md).

## Played in the game

Last updated: 2026-12-14.

The game is being played from a new account. Progress so far: **Adventure Rank 50, the Prologue
(Mondstadt) finished.** Logging out and back in continues where it stopped.

<!-- GCLauncher reads the next line; keep the words "Main story works up to" and the bold name. -->
Main story works up to: **When the Wind Dies Down**, the end of Prologue Act III (read from
the server's database on 2026-12-14), including the seals in Stormterror's Lair and the fight
against Dvalin (see "Still open" for the known bugs there). "Chasing Shadows" was played to the end, including the chest
with the key. Story Quests and side quests finished on the same account: Kaeya's Troubles,
Mystery of the Arcadian Ruins, Kaeya's Gain, License to Glide, Glide With the Wind, They Call Him
Raptor, Outrider Style and Mondstadt Glider.

Found while playing, and fixed:

| Where | What went wrong | Fixed in |
| --- | --- | --- |
| Logging in again | The client returned to the login screen. | v7.2.0-1 |
| Mailbox | It kept "receiving mail". | v7.2.0-4 |
| Dying | OK on the revive notice did nothing. | v7.2.0-3 |
| "Kaeya's Problem" | Stopped at "Go to the Adventurers' Guild": Cyrus had nothing to say. | v7.2.0-12, v7.2.0-13 |
| "Secret Pirate Treasure" (Kaeya's Story Quest) | The chest with the riddle never appeared. | v7.2.0-13 |
| Lisa's Story Quest | A step inside the Knights of Favonius headquarters. | v7.2.0-12 |
| Amber's flight exam | Fast gliding skipped the ring checkpoints, so the exam timed out. | v7.2.0-18 |
| Viewpoints | Looking at one did nothing. | after v7.2.0-18 |
| Achievements | None were granted for quests, regions, waypoints or chests. | after v7.2.0-18 |
| "Chasing Shadows" (Fatui hideout) | The markers of finished rooms stayed and kept pointing at them. | v7.2.0-27 (tested in the game 2026-12-10) |
| City reputation (Hertha) | Opening it showed a blank page and the client froze. | v7.2.0-28 (tested in the game 2026-12-11: no freeze; the chat message added afterwards is not yet tested) |
| "Collector of Anemo Sigils" (Marjorie) | The quest started before Paimon's remark about the stall. | v7.2.0-28 (not yet tested in the game) |
| Stormterror's Lair portal (listed as "Spiral Abyss portal" in v7.2.0-28) | Teleporting to it gave a server error. | v7.2.0-28 (tested in the game 2026-12-12); rule corrected in v7.2.0-29 |
| Stormterror's Lair wind current | After the three Seelies, the wind current up to the portal was gone after logging out. | v7.2.0-29 (tested 2026-12-12 and 2026-12-13) |
| "Break the seal in Stormterror's Lair", the seal with the battle | Only one of the three enemies came, so the battle always ended with "The ceremony failed". | after v7.2.0-29 (tested in the game 2026-12-13) |
| Electro Hypostasis | The rebirth prisms never appeared, so the boss healed back up. | after v7.2.0-29 (tested in the game 2026-12-13 on the open-world boss) |
| World quest *In the Aftermath* | The roadblocks and the hilichurl totems of the camps had infinite HP, so they could not be destroyed and the quest stopped. | after v7.2.0-29 (tested in the game 2026-12-13, quest finished) |

Still open:

- "Break the seal in Stormterror's Lair" (Prologue Act III) works when each seal is done in one
  go: collect the lights and bring them straight to the seal. Known bugs (seen 2026-12-13):
  - Walking far away with lights not yet brought to the seal loses them, and the light beams do
    not come back. Teleport somewhere else and back (or log out and in), and they are there again.
  - After the lights are put into the seal, they keep flying around the character for a while.
  - The seal battle shows no timer.
- "Defeat Dvalin" (Prologue Act III, second part of the fight): climbing onto Dvalin to reach his
  weak spot does not work (seen 2026-12-13). The client reports the climb modifier, but the
  server numbers Dvalin's abilities differently from the client, does not find the modifier and
  never places the climb collider (gadget 42901069). Workaround: hit the weak spot with an aimed
  shot from a bow, for example with the trial Venti of this fight (tested 2026-12-13). In the weekly
  boss domain of Dvalin, climbing onto him works (tested 2026-12-13); whether the story fight is
  meant to allow climbing at all is not checked.

- *Caribert*, *Destined Encounter* (tested 2026-12-11 on a test account set up with
  `quest chapters`): the act shows up in the quest log after Sumeru Act V and its first steps
  work. Step 800907 waits for a scene that never plays, and the house it leads to (scene 20180)
  is empty. The scene scripts of group 133302739 and of scene 20180 are missing from every
  resource pack the server has; without them the people to talk to are not there. Since then the
  server skips such steps (see [Missing scene scripts](#missing-scene-scripts)). Tested
  2026-12-11: the sphere steps are skipped with a chat message, the two Hilichurls of
  "Check out the situation outside" (group 133302728, loaded by the server now) can be fought,
  and the quest goes on to "Talk to Dain" (800918). From there the server skipped the house and
  cavern steps of *Fortune-Mocking Pedigree* and *A Lamenter at Fate's End* by itself, up to
  "Enter the cavern again" in *Portended Fate* (801214), which the rule for cutscenes into
  empty domains now skips too (not yet played). Two steps were finished by `quest finish` while
  their rules were being added (800909, 800917).

- The door of the Knights of Favonius headquarters showed no way in. Probably expected: at the time the player was early in a quest that had not opened it yet. Not checked again.

If a quest gets stuck for you, please open an issue with the quest name and the step it shows.

## Automatic story walk

[`StoryWalkTest`](../src/test/java/emu/grasscutter/game/quest/StoryWalkTest.java) creates a new
player with the real resource pack and plays every quest step the way the client reports it:
cutscene watched, area entered, NPC talked to, item picked up or handed over, and so on. Where
the player picks what to hand over and the story branches on it, the walk takes the first choice.
When a quest asks for a higher Adventure Rank than the quest rewards gave, the walk raises it, as a player would by
exploring. It checks the server's side of the story, meaning that each step starts and the next
quest follows. It cannot check fights, scene scripts or what the client shows, so a passing walk
does not prove that a chapter plays well. The walk can save its player and go on from there later
([`StoryWalkFromChapterTest`](../src/test/java/emu/grasscutter/game/quest/StoryWalkFromChapterTest.java)
with `GRASSCUTTER_STORY_SAVE` and `GRASSCUTTER_STORY_FROM=snapshot:<name>`), so a fix in a late
chapter is checked in minutes instead of a full walk from the prologue.

Every main quest with every step id, in the order the walk played them and marked by how each
step went (played, skipped for missing scene scripts, forced, repaired start condition, where it
stops): [Archon Quests](storywalk-archon.md), [Story Quests](storywalk-story.md) and
[world quests](storywalk-world.md). These lists are generated by `tools/storywalk-md.py` after
each walk. The latest walk in short:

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
| Chapter III Act VI *Caribert*, *Destined Encounter* to *Portended Fate* | complete; started by the act start rules. In the game it starts (tested 2026-12-11) but stops in *Destined Encounter*: see below |
| *Inversion of Genesis* (chapter 1307), *The Night-Bird Falls at the Curtain's Call* to *As Though Morning Dew* | complete (stopped at step 303125 until 2026-12-11, see "Steps that wait for each other" below) |
| Chapter IV Act I (Fontaine), *Soloist's Prologue* to *Lies Cast Shadows Under Gathered Lights* | complete (stopped at steps 400518 and 400618 until 2026-12-11) |
| Chapter IV Act II, *Like the Faint Moonlight of Yesteryear* to *When All Return to the Waters* | complete (stopped at step 400223 until 2026-12-11, see "Diving in Fontaine" below) |
| Chapters 1403 to 1405 (rest of Fontaine), *A Tea Party Most Thorny* to *Finale* | complete; they start on their own after Act II |
| Chapter IV Act VI (chapter 1406), *Cold Case Commission* to *World-Order Narration* | complete; started by the act start rules |
| Chapter V (Natlan, chapters 1500 to 1506), *Natlan! A New Adventure* to *A Space and Time Without You* | complete; Act I and chapter 1506 started by the act start rules, the acts in between on their own. Many steps are skipped (missing scene scripts) |
| Nod-Krai Prelude to Act V (chapters 1602, 1600, 1601, 1603 to 1605), *Flamelets* to *Ripples That Will Never Reach* | complete; the Prelude, Acts I, III and V started by the act start rules, *Smoldering* after *Flamelets* by a hand-off rule (`main_quest_handoffs.json`), the rest on their own |
| Nod-Krai Act VI (chapter 1606), *Where Does Her Name Rest?* to *Return to the Moon* | stops at step 602731 in *The Night the Moon Returns Home*: it waits for a quest variable that the client sets, which the walk cannot do |
| Nod-Krai Acts VII to X (chapters 1607 to 1611) | start rules are in place (Acts VII and IX); not reached by the walk yet |
| Snezhnaya (chapters 1700 to 1703), *Into the Wind, Into the Frigid North* to *Black Feathers Scattered at Parting* | complete; Acts I and III started by the act start rules (AR 18 and Prologue Act III; after *Mistilteinn*). Act I looped at step 701139 until 2026-12-12, see "Retry branches" below. Freeing Paimon in Act I (step 701104) needs a scene script that is only a stub in the resource pack; since 2026-12-12 the server skips that step with a chat message (tested in the game on 2026-12-13: the quest goes on with "Take a picture for Paimon") |

In total about 6900 quest steps finish on the walk (story, Story Quests and world quests; most
of them by the walk's own actions, the rest on their own or skipped), and it ends at Adventure
Rank 51.

## Known gaps in the game data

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

### Missing scene scripts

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
actions address a group without a script. When one of several finish conditions is enough, the
step only counts if none of them can be met; waiting for a step that only starts after this one
does not count as a way to finish. A step that only waits for a cutscene counts too when every
step after it is set in a scene or domain without scripts: the cutscene leads there (Caribert
800909 and 801018 lead into the empty house, 801214 into the cavern). Numbers for the 7.2 data with the scripts of the resource pack this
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
| The acts of the walk table above, up to Sumeru Act V | 1 (*Jnagarbha Day*: one hidden step) | 1 |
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
entered, with ids, names and reasons: [unplayable-quests.md](unplayable-quests.md).

What the server does with them (`UnplayableQuests`):

- **Archon Quests, Story Quests and world quests that matter** skip an unplayable step as soon
  as it starts, as if the player had just done it, and the chat says which step was skipped and
  why. The story goes on, but the skipped parts (talks, cutscenes, fights, domains) are not
  played. Steps that were already running are skipped at the next login.
- **World quests that matter to nothing else are not offered.** A broken world quest stays if
  another quest waits for it, if it unlocks something (an area, a waypoint, an open state,
  gliding) or if its reward holds a weapon, namecard, gadget, furnishing blueprint, outfit or
  character. Of the 470 broken world quests, 125 stay and 345 are not offered. `quest add` still
  adds them.
- **Domains without scene scripts cannot be entered.** The chat says why. Of 2050 domain scenes,
  778 have block scripts and 1220 cannot be entered. 60 Artifact, Talent and Weapon domains
  have a built-in stand-in (`MissingDomainFallbackManager`) and stay open.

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

## Running the walk

To run it yourself, with MongoDB running and `resources/` in place:

```sh
GRASSCUTTER_STORY_TEST=1 ./gradlew test -PskipHandbook=1 --tests '*StoryWalkTest'
```

The report is written to `build/story-walk.txt`.
