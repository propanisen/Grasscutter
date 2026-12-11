# Story progress

How far the story gets on this server is checked in two ways: by playing in the game, and by an
automatic story walk on the server. The overview of all other parts of the game is in
[status.md](status.md).

## Played in the game

Last updated: 2026-12-10.

The game is being played from a new account. Progress so far: **Adventure Rank 41, in
Mondstadt.** Logging out and back in continues where it stopped.

Main story works up to: **Behind the Scenes** (the last Archon Quest finished on the played
account, read from the server's database on 2026-12-10). The next one, "Chasing Shadows", is
being played; it stops in the Fatui hideout (see *Still open* below).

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
| "Chasing Shadows" (Fatui hideout) | The markers of finished rooms stayed and kept pointing at them. | Unreleased (tested in the game 2026-12-10) |

Still open:

- *Caribert*, *Destined Encounter* (tested 2026-12-11 on a test account set up with
  `quest chapters`): the act shows up in the quest log after Sumeru Act V and its first steps
  work. Step 800907 waits for a scene that never plays, and the house it leads to (scene 20180)
  is empty. The scene scripts of group 133302739 and of scene 20180 are missing from every
  resource pack the server has; without them the people to talk to are not there. Getting past
  this needs `quest finish`.

- The door of the Knights of Favonius headquarters showed no way in. Probably expected: at the time the player was early in a quest that had not opened it yet. Not checked again.
- "Chasing Shadows" (Fatui hideout): with the marker fix, the three rooms needed for the key
  were done (2026-12-10). Whether the chest with the key and the rest of the quest work is not
  checked yet.

If a quest gets stuck for you, please open an issue with the quest name and the step it shows.

## Automatic story walk

[`StoryWalkTest`](../src/test/java/emu/grasscutter/game/quest/StoryWalkTest.java) creates a new
player with the real resource pack and plays every quest step the way the client reports it:
cutscene watched, area entered, NPC talked to, item picked up or handed over, and so on. Where
the player picks what to hand over and the story branches on it, the walk takes the first choice.
When a quest asks for a higher Adventure Rank than the quest rewards gave, the walk raises it, as a player would by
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
| Chapter III Act VI *Caribert*, *Destined Encounter* to *Portended Fate* | complete; started by the act start rules. In the game it starts (tested 2026-12-11) but stops in *Destined Encounter*: see below |
| *Inversion of Genesis* (chapter 1307), *The Night-Bird Falls at the Curtain's Call* to *The Kabukimono's Finale* | stops at step 303125 in *The Kabukimono's Finale* |
| Chapter IV Act I (Fontaine), *Soloist's Prologue* to *The City of Rains and Remembrance* | stops at step 400518 in *The City of Rains and Remembrance* |
| Chapter IV Act II and later | not reached |

In total the walk finishes about 4830 quest steps and 740 main quests (story, Story Quests and
world quests), and ends at Adventure Rank 48.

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
- **Missing quest actions.** The 7.2 data lost the actions of about 4500 steps that spawn
  chests, monsters or NPCs. They are put back from the 6.5 data (`restored_execs_6_5.json`).
  A step that was already running before an update does not run them again.

The walk fires talks directly and does not check when the game would offer them, so it cannot
find talks that never appear. Steps that need a quest item the player picks up in the world
also stay waiting in the walk.

## Running the walk

To run it yourself, with MongoDB running and `resources/` in place:

```sh
GRASSCUTTER_STORY_TEST=1 ./gradlew test -PskipHandbook=1 --tests '*StoryWalkTest'
```

The report is written to `build/story-walk.txt`.
