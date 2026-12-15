# Technical notes

Notes for developers on how parts of the server work and why. Players and server owners will
find what they need in [status.md](../status.md), [story.md](../story.md) and
[setup.md](../setup.md).

Most notes were written for game 7.1 or early 7.2 work (the date is the last change). The classes
they name all still exist, but the details were not checked line by line against the current
code. For 7.2 packet and field numbers, the full client protocol dump in
[capyb2222/genshin-protocol](https://github.com/capyb2222/genshin-protocol)
(`7.2.0/OSRELWin7.2.0.proto`) comes first.

## Protocol

| Note | About | Changed |
| --- | --- | --- |
| [protocol-7.2-gaps.md](protocol-7.2-gaps.md) | Packets and fields still missing or unverified in 7.2. The top part is newer than the checklist below it. | 2026-12-06 |
| [protocol-generation-7.2.md](protocol-generation-7.2.md) | How the 7.2 protocol files were made. | 2026-11-05 |
| [protocol-7.2-verified-bindings.json](protocol-7.2-verified-bindings.json) | Evidence index for verified packet numbers. | 2026-11-19 |
| [config-route-timing.md](config-route-timing.md) | Platform routes from the configuration. | 2026-10-14 |
| [fiddlerscript.txt](fiddlerscript.txt) | Fiddler script for Windows that sends the game's login requests to a server on the same machine (`127.0.0.1:8088`), instead of a client patch. | 2026-09-19 |

## Configuration and data

| Note | About | Changed |
| --- | --- | --- |
| [config-layout.md](config-layout.md) | Which settings live in which file. | 2026-12-03 |
| [resource-namespaces.md](resource-namespaces.md) | Resource namespaces. | 2026-12-03 |
| [openstate-login-config.md](openstate-login-config.md) | Which features are unlocked at login. | 2026-10-12 |
| [map-fog-config.md](map-fog-config.md) | Map fog settings. | 2026-10-13 |
| [reference/data/](reference/data/) | Archived shop and banner data, not loaded by the server. | 2026-12-03 |

## Rewards

| Note | About | Changed |
| --- | --- | --- |
| [rewards/external-configuration.md](rewards/external-configuration.md) | Editing reward tables. | 2026-12-03 |
| [rewards/language-design.md](rewards/language-design.md) | The `.lcss` and YAML reward table format. | 2026-12-03 |
| [rewards/source-provenance.md](rewards/source-provenance.md) | Where reward numbers come from. | 2026-12-03 |
| [examples/world-boss-artifacts.md](examples/world-boss-artifacts.md) | Example: World Boss artifact drops. | 2026-12-03 |
| [trans-point-rewards.md](trans-point-rewards.md) | Rewards for unlocking Teleport Waypoints. | 2026-10-22 |
| [domain-claim-receipt-recovery.md](domain-claim-receipt-recovery.md) | Domain reward claim receipts. | 2026-12-03 |
| [handbook-claim-validation.md](handbook-claim-validation.md) | Checks on Adventurer Handbook claims. | 2026-10-14 |
| [achievement-goal-request-validation.md](achievement-goal-request-validation.md) | Checks on achievement category claims. | 2026-10-16 |

## World and gameplay

| Note | About | Changed |
| --- | --- | --- |
| [map-waypoints-and-chasm-7.2.md](map-waypoints-and-chasm-7.2.md) | Waypoint icons and the Chasm map in 7.2. | 2026-12-06 |
| [domain-handbook-unlock.md](domain-handbook-unlock.md) | Domain discovery state. | 2026-12-03 |
| [blossom-lua-encounters.md](blossom-lua-encounters.md) | Ley Line Outcrop encounters. | 2026-12-03 |
| [daily-commission-encounters.md](daily-commission-encounters.md) | Commission encounters near the player. | 2026-10-16 |
| [daily-commission-login-board.md](daily-commission-login-board.md) | The commission board at login. | 2026-10-16 |
| [story-playtest.md](story-playtest.md) | What broke while playing the story. | 2026-12-14 |
| [story-walk.md](story-walk.md) | The automatic story walk and its results. | 2026-12-14 |
| [quest-data-gaps.md](quest-data-gaps.md) | Lost start conditions, missing scene scripts, and the repairs. | 2026-12-14 |
| [quest/dungeon-login-rollback.md](quest/dungeon-login-rollback.md) | Logging in again from inside a domain. | 2026-10-11 |
| [parent-quest-video-keys-7.2.md](parent-quest-video-keys-7.2.md) | Video keys of quest cutscenes. | 2026-11-28 |
| [dive-stamina.md](dive-stamina.md) | Diving stamina in Fontaine. | 2026-11-29 |
| [ice-creature-7.2-types-limits.md](ice-creature-7.2-types-limits.md) | Ice Creatures: types and limits. | 2026-11-29 |
| [ice-creature-energy-7.2.md](ice-creature-energy-7.2.md) | Ice Creature wheel and energy. | 2026-11-30 |
| [appearance-snezhnaya-7.2.md](appearance-snezhnaya-7.2.md) | Snezhnaya area UI and appearance. | 2026-11-29 |
| [teapot-scene-and-layout-7.2.md](teapot-scene-and-layout-7.2.md) | Serenitea Pot scene and layouts. | 2026-12-06 |
| [beyond-services-7.2.md](beyond-services-7.2.md) | Miliastra Wonderland hall, profile and avatars. | 2026-11-29 |
| [beyond-gacha-items-hall-7.2.md](beyond-gacha-items-hall-7.2.md) | Miliastra Wonderland wishes and items. | 2026-11-30 |
| [tps/README.md](tps/README.md) | Third-person shooter weapons, with matching tools. | 2026-10-17 |
| [inventory-capacity-and-give-all.md](inventory-capacity-and-give-all.md) | Inventory size and `give all`. | 2026-12-06 |
| [game-speed-7.2.md](game-speed-7.2.md) | The game speed command. | 2026-11-29 |

## Commands and plugins

| Note | About | Changed |
| --- | --- | --- |
| [cli-picocli-migration.md](cli-picocli-migration.md) | The command line and its syntax. | 2026-12-03 |
| [plugin-command-api-v5.md](plugin-command-api-v5.md) | Writing commands in plugins. | 2026-12-03 |
