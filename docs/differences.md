# Differences from the official game

What this server does differently from the official game, on purpose. Most of it can be changed
in `config.json`; [setup.md](setup.md#settings) has the details. Things that are different
because they do not work yet are listed in [status.md](status.md) instead.

## Rewards and gifts

| What | Official game | Here | Setting |
| --- | --- | --- | --- |
| Reward amounts | 1× | Any factor, e.g. 8×: quests, chests, drops, gathering, achievements, Adventure Rank, commissions, expeditions, offerings, events, tutorials. Mora, Primogems, experience (Adventure EXP, Companionship EXP, character and weapon EXP materials) and materials are multiplied; quest items, keys, oculi, Resin, characters, weapons and artifacts are not, and neither are purchases, crafting, mail or `give`. The default is 1×. | `rates.rewards` |
| Battle Pass rewards | 1× | Their own factor per track, e.g. 4× free and 8× paid. | `rates.battlePassFree`, `rates.battlePassPaid` |
| Welcome mail | none | 1,000,000 Primogems and 10,000,000 Mora. | `joinOptions.welcomeMail` |
| Genesis Crystals | bought with money | 100,000 in a second welcome mail, for outfits in the shop. | `joinOptions.extraWelcomeMails` |
| Paid Battle Pass track | bought with money | Can be given to every player, or to one with `battlepass paid on`. | `battlePassPaidForAll` |
| Release notes | announcements board | A mail with the notes of every new release. | |
| Birthday letters | characters up to 3.4 write their own | The original letters up to 3.4; for later characters Paimon writes the letter, with the character's real gift where it is known. | `birthdayMail.characterLetters` |

## Wishes

| What | Official game | Here | Setting |
| --- | --- | --- | --- |
| Banners | A new event banner every three weeks, plus the standard and weapon banners. | One permanent Chronicle banner (*晨风之诗*) on which every 5-star character and weapon of 7.2 can be picked as the Epitomized Path target. It costs Intertwined Fates, as in the game, bought in the shop with Primogems; the welcome mail has 1,000,000 Primogems. Its pool is in `data/Banners.json`. | |
| Banner rotation | A new event banner every three weeks. | Instead of the Chronicle banner, the event banners of every version from 1.0 on can run one after another, a new one every week from the server's first day, starting with Venti and starting over after the last. The same for every player. Off by default. | `bannerRotation`, see [setup.md](setup.md#wish-banners) |

## Menus and pages

| What | Official game | Here | Setting |
| --- | --- | --- | --- |
| Paimon menu | every icon | Cloud gaming is hidden by default; any icon in the list can be hidden. | `dispatch.hiddenMenuIcons` |
| Feedback button | official support page | This server's own `/feedback` page. | `dispatch.feedbackUrl` |
| Community button | HoYoLAB | This project on GitHub. | `dispatch.communityUrl` |
| Watermark | none | `Grasscutter 7.2.0 \| UID: <uid>` in the bottom right corner. | |

## Achievements

| What | Official game | Here |
| --- | --- | --- |
| Earning them later | Granted only when they happen. | Achievements for quests, regions and waypoints the player reached before the server granted them are granted at the next login. |

## Quests

| What | Official game | Here | Setting |
| --- | --- | --- | --- |
| Enemies at a quest place | The quest replaces or empties the open-world enemy groups there. | Many of those quest groups are missing from the resource packs. Instead, while a step with a map marker runs, open-world enemies that do not belong to a quest are not spawned within 100 m of the groups the step works with (enemies a group script adds itself, such as a seal battle, always spawn). The exact marker position is client data, so steps that only talk to someone or point at a client-side place are not covered. | `questing.monsterFreeRadius`, see [setup.md](setup.md#quests) |

## Player commands

| What | Official game | Here |
| --- | --- | --- |
| Oculi | Found one by one on the map. | `/gm oculus collect <region\|all>` collects all of a region at once; they disappear from the map and go into the bag. `/gm help` lists what a player can do. See [setup.md](setup.md#commands). |

## Admin commands

The server console and players with the permission can change things the game does not let you
change, for example:
- the World Level with `setprop wl <n> @<uid>`, since the game's own button to lower it does not
  work yet;
- achievements with `achievement grant <id> @<uid>`;
- mails with items with `mail send`.
