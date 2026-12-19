# The automatic story walk

[`StoryWalkTest`](../../src/test/java/emu/grasscutter/game/quest/StoryWalkTest.java) creates a new
player with the real resource pack and plays every quest step the way the client reports it:
cutscene watched, area entered, NPC talked to, item picked up or handed over, and so on. Where the
player picks what to hand over and the story branches on it, the walk takes the first choice. When
a quest asks for a higher Adventure Rank than the quest rewards gave, the walk raises it, as a
player would by exploring. It checks the server's side of the story, meaning that each step starts
and the next quest follows. It cannot check fights, scene scripts or what the client shows, so a
passing walk does not prove that a chapter plays well. The walk can save its player and go on from
there later
([`StoryWalkFromChapterTest`](../../src/test/java/emu/grasscutter/game/quest/StoryWalkFromChapterTest.java)
with `GRASSCUTTER_STORY_SAVE` and `GRASSCUTTER_STORY_FROM=snapshot:<name>`), so a fix in a late
chapter is checked in minutes instead of a full walk from the prologue.

Every main quest with every step id, in the order the walk played them and marked by how each step
went, is in the wiki:

- [Archon Quests](https://github.com/propanisen/Grasscutter/wiki/Story-walk-Archon-Quests)
- [Story Quests](https://github.com/propanisen/Grasscutter/wiki/Story-walk-Story-Quests)
- [World quests](https://github.com/propanisen/Grasscutter/wiki/Story-walk-world-quests)

These lists are made by `tools/storywalk-md.py` after each walk and copied to the wiki by
`tools/wiki-build.py`. The latest walk in short:

- **Prologue Act I, from waking up to First Stage Ended**: complete
- **Prologue Act II, Shadow Over Mondstadt to Reunion With the Dragon**: complete, 2 fights
  skipped
- **Prologue Act III, Hurdle to When the Wind Dies Down**: complete, 2 fights skipped
- **Amber's and Razor's Story Quests (from AR 8 and AR 21)**: complete, 4 fights skipped
- **Chapter I Act I, Rite of Descension to Dust to Dust**: complete, 1 fight skipped
- **Chapter I Act II, An Organization Known as Wangsheng to Zhongli's Treat**: complete, 1 fight
  skipped
- **Chapter I Act III, The Floating Palace to The Fond Farewell**: complete, 3 fights skipped
- **Interlude Bough Keeper: Dainsleif**: complete
- **Chapter I Act IV, Involuntary Sacrifice to A Soul Set Apart**: complete
- **Chapter II Act I (Inazuma, from AR 30), A Path Through the Storm to A Flower Blooms in a
  Prison**: complete, 1 fight skipped
- **Yoimiya's Story Quest, The Firework Girl's Strange Stories to Together Under the Fireworks**:
  complete
- **Ayaka's Story Quest, A Private Commission to With You**: complete
- **Chapter II Act II, Amidst Stormy Judgment**: complete
- **Chapter II Act III, In the Name of the Resistance to Wishes**: complete, 2 fights skipped
- **Chapter II Act IV (Liyue), Jade Chamber Rising to Where the Heart Finds Rest**: complete
- **Interlude Chapter Act II, In the Depths, an Unexpected Reunion to The Black Serpent Knights'
  Glory**: complete
- **Interlude Chapter Act III, The Unexpected Guest to At Tunnel's End, Light**: complete
- **Chapter III Act I (Sumeru, from AR 35), A Forest of Change to Ever So Close**: complete
- **Chapter III Act II, The Coming of the Sabzeruz Festival to The End of the Sabzeruz Festival**:
  complete
- **Chapter III Act III, Like a Triumphant Hero to The Four at Loggerheads**: complete
- **Chapter III Act IV, The Missing Village Keepers to Secret of the Scorching Desert**: complete
- **Chapter III Act V, Through the Predawn Night to A Toast to Victory**: complete
- **Chapter III Act VI Caribert, Destined Encounter to Portended Fate**: complete; started by the
  act start rules. In the game it starts (tested 2026-12-11) but stopped in *Destined Encounter*:
  see [story-playtest.md](story-playtest.md#caribert)
- **Inversion of Genesis (chapter 1307), The Night-Bird Falls at the Curtain's Call to As Though
  Morning Dew**: complete (stopped at step 303125 until 2026-12-11, see
  [quest-data-gaps.md](quest-data-gaps.md))
- **Chapter IV Act I (Fontaine), Soloist's Prologue to Lies Cast Shadows Under Gathered Lights**:
  complete (stopped at steps 400518 and 400618 until 2026-12-11)
- **Chapter IV Act II, Like the Faint Moonlight of Yesteryear to When All Return to the Waters**:
  complete (stopped at step 400223 until 2026-12-11, see [quest-data-gaps.md](quest-data-gaps.md))
- **Chapters 1403 to 1405 (rest of Fontaine), A Tea Party Most Thorny to Finale**: complete; they
  start on their own after Act II
- **Chapter IV Act VI (chapter 1406), Cold Case Commission to World-Order Narration**: complete;
  started by the act start rules
- **Chapter V (Natlan, chapters 1500 to 1506), Natlan! A New Adventure to A Space and Time Without
  You**: complete; Act I and chapter 1506 started by the act start rules, the acts in between on
  their own. Many steps are skipped (missing scene scripts)
- **Nod-Krai Prelude to Act V (chapters 1602, 1600, 1601, 1603 to 1605), Flamelets to Ripples That
  Will Never Reach**: complete; the Prelude, Acts I, III and V started by the act start rules,
  *Smoldering* after *Flamelets* by a hand-off rule (`main_quest_handoffs.json`), the rest on
  their own
- **Nod-Krai Act VI (chapter 1606), Where Does Her Name Rest? to Return to the Moon**: stops at
  step 602731 in *The Night the Moon Returns Home*: it waits for a quest variable that the client
  sets, which the walk cannot do
- **Nod-Krai Acts VII to X (chapters 1607 to 1611)**: start rules are in place (Acts VII and IX);
  not reached by the walk yet
- **Snezhnaya (chapters 1700 to 1703), Into the Wind, Into the Frigid North to Black Feathers
  Scattered at Parting**: complete; Acts I and III started by the act start rules (AR 18 and
  Prologue Act III; after *Mistilteinn*). Act I looped at step 701139 until 2026-12-12, see
  [quest-data-gaps.md](quest-data-gaps.md). Freeing Paimon in Act I (step 701104) needs a scene
  script that is only a stub in the resource pack; since 2026-12-12 the server skips that step
  with a chat message (tested in the game on 2026-12-13: the quest goes on with "Take a picture
  for Paimon")
- **Snezhnaya Acts V to VIII (chapters 1704 to 1707, 7.2 and 7.3)**: complete on the walk of
  2026-12-19 from a snapshot after Act IV (main quests 7030, 7031, 7023, 7028, 7033 to 7037);
  23 steps skipped because their scenes have no scripts. Each act starts by the act start rules
  (AR 18, after the act before it). The 7.3 data has neither start nor finish conditions for
  these steps in the quest table: the finish conditions come from the per-quest files, and the
  steps are chained by their order (`PlaceholderOrderChain`, derived, not yet tested in the
  game). Main quests 7025 to 7027 and 7029 carry the chapter id of Act VI but are not part of
  the act and are not started.

In total about 6900 quest steps finish on the walk (story, Story Quests and world quests; most of
them by the walk's own actions, the rest on their own or skipped), and it ends at Adventure Rank
51.

## Running the walk

To run it yourself, with MongoDB running and `resources/` in place:

```sh
GRASSCUTTER_STORY_TEST=1 ./gradlew test -PskipHandbook=1 --tests '*StoryWalkTest'
```

The report is written to `build/story-walk.txt`.
