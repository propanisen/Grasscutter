# Story playtest notes

Details behind [story.md](../story.md): what broke while playing the story, and what was found
out.

## Fixed

- **Logging in again**: The client returned to the login screen. Fixed in v7.2.0-1.
- **Mailbox**: It kept "receiving mail". Fixed in v7.2.0-4.
- **Dying**: OK on the revive notice did nothing. Fixed in v7.2.0-3.
- **"Kaeya's Problem"**: Stopped at "Go to the Adventurers' Guild": Cyrus had nothing to say.
  Fixed in v7.2.0-12, v7.2.0-13.
- **"Secret Pirate Treasure" (Kaeya's Story Quest)**: The chest with the riddle never appeared.
  Fixed in v7.2.0-13.
- **Lisa's Story Quest**: A step inside the Knights of Favonius headquarters. Fixed in v7.2.0-12.
- **Amber's flight exam**: Fast gliding skipped the ring checkpoints, so the exam timed out. Fixed
  in v7.2.0-18.
- **Viewpoints**: Looking at one did nothing. Fixed after v7.2.0-18.
- **Achievements**: None were granted for quests, regions, waypoints or chests. Fixed after
  v7.2.0-18.
- **"Chasing Shadows" (Fatui hideout)**: The markers of finished rooms stayed and kept pointing at
  them. Fixed in v7.2.0-27 (tested in the game 2026-12-10).
- **City reputation (Hertha)**: Opening it showed a blank page and the client froze. Fixed in
  v7.2.0-28 (tested in the game 2026-12-11: no freeze; the chat message added afterwards is not
  yet tested).
- **"Collector of Anemo Sigils" (Marjorie)**: The quest started before Paimon's remark about the
  stall. Fixed in v7.2.0-28, not yet tested in the game.
- **Stormterror's Lair portal (listed as "Spiral Abyss portal" in v7.2.0-28)**: Teleporting to it
  gave a server error. Fixed in v7.2.0-28 (tested in the game 2026-12-12); rule corrected in
  v7.2.0-29.
- **Stormterror's Lair wind current**: After the three Seelies, the wind current up to the portal
  was gone after logging out. Fixed in v7.2.0-29 (tested 2026-12-12 and 2026-12-13).
- **"Break the seal in Stormterror's Lair", the seal with the battle**: Only one of the three
  enemies came, so the battle always ended with "The ceremony failed". Fixed after v7.2.0-29
  (tested in the game 2026-12-13).
- **Electro Hypostasis**: The rebirth prisms never appeared, so the boss healed back up. Fixed
  after v7.2.0-29 (tested in the game 2026-12-13 on the open-world boss).
- **World quest *In the Aftermath***: The roadblocks and the hilichurl totems of the camps had
  infinite HP, so they could not be destroyed and the quest stopped. Fixed after v7.2.0-29 (tested
  in the game 2026-12-13, quest finished).

## Climbing onto Dvalin

"Defeat Dvalin" (Prologue Act III, second part of the fight): climbing onto Dvalin to reach his
weak spot does not work (seen 2026-12-13). The client reports the climb modifier, but the server
numbers Dvalin's abilities differently from the client, does not find the modifier and never
places the climb collider (gadget 42901069). Workaround: hit the weak spot with an aimed shot from
a bow, for example with the trial Venti of this fight (tested 2026-12-13). In the weekly boss
domain of Dvalin, climbing onto him works (tested 2026-12-13); whether the story fight is meant to
allow climbing at all is not checked.

## Caribert

*Caribert*, *Destined Encounter* (tested 2026-12-11 on a test account set up with `quest
chapters`): the act shows up in the quest log after Sumeru Act V and its first steps work. Step
800907 waits for a scene that never plays, and the house it leads to (scene 20180) is empty. The
scene scripts of group 133302739 and of scene 20180 are missing from every resource pack the
server has; without them the people to talk to are not there. Since then the server skips such
steps (see [Missing scene scripts](quest-data-gaps.md#missing-scene-scripts)). Tested 2026-12-11:
the sphere steps are skipped with a chat message, the two Hilichurls of "Check out the situation
outside" (group 133302728, loaded by the server now) can be fought, and the quest goes on to "Talk
to Dain" (800918). From there the server skipped the house and cavern steps of *Fortune-Mocking
Pedigree* and *A Lamenter at Fate's End* by itself, up to "Enter the cavern again" in *Portended
Fate* (801214), which the rule for cutscenes into empty domains now skips too (not yet played).
Two steps were finished by `quest finish` while their rules were being added (800909, 800917).
