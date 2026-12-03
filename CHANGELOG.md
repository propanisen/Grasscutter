# Changelog

Changes per release of Grasscutter 7.2.0. Release tags are `v7.2.0-N`, where `N` counts releases
for game version 7.2.0. Changes waiting for the next release are listed under **Unreleased**.

## Unreleased

### Added

- **Automatic story walk.** `StoryWalkTest` creates a new player with the real resource pack and
  plays every quest step the way the client reports it, then writes how far the story got to
  `build/story-walk.txt`. It needs MongoDB and the resources, so it only runs with
  `GRASSCUTTER_STORY_TEST=1`. The first walk gets through the Prologue and Chapter I Acts I to III
  (543 steps in 68 main quests); Chapter I Act IV does not start because it also waits for two
  character Story Quests.
- README sections on [GCLauncher](https://github.com/propanisen/GCLauncher) and on story progress.

## v7.2.0-1 (2026-12-03)

First release of this project, based on [AstaPS](https://github.com/MeChen618/AstaPS) at
`fd21ff86`.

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
