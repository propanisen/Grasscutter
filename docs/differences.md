# Differences from the official game

What this server does differently from the official game, on purpose. Most of it can be changed
in `config.json`; [setup.md](setup.md#settings) has the details. Things that are different
because they do not work yet are listed in [status.md](status.md) instead.

## Rewards and gifts

| What | Official game | Here | Setting |
| --- | --- | --- | --- |
| Reward amounts | 1× | Any factor, e.g. 8× (see below). The default is 1×. | `rates.rewards` |
| Battle Pass rewards | 1× | Their own factor per track, e.g. 4× free and 8× paid. | `rates.battlePassFree`, `rates.battlePassPaid` |
| Story Keys | one per 8 commissions, at most 3 kept | Always at least 8, used ones come back at once. | `storyKeys` |
| Welcome mail | none | 1,000,000 Primogems and 10,000,000 Mora. | `joinOptions.welcomeMail` |
| Genesis Crystals | bought with money | 100,000 in a second welcome mail, for outfits in the shop. | `joinOptions.extraWelcomeMails` |
| Wonderland currencies | earned or bought | 1,000,000 of each once by mail. | `miliastraStartCurrency` |
| Paid Battle Pass track | bought with money | Can be given to every player, or to one with `battlepass paid on`. | `battlePassPaidForAll` |
| Release notes | announcements board | The notes of the last five releases on the board, and a short mail for every new one. | |
| Birthday letters | characters up to 3.4 write their own | For later characters Paimon writes the letter. | `birthdayMail.characterLetters` |

**Reward amounts:**
- Multiplied: Mora, Primogems, all kinds of experience, and materials. This covers quests, chests,
  drops, gathering, achievements, Adventure Rank, commissions, expeditions, offerings, events and
  tutorials.
- Not multiplied: quest items, keys, oculi, Resin, recipes, blueprints, characters, weapons and
  artifacts.
- Purchases, crafting, mail and `give` also stay at 1×.

**Birthday letters:** they come with the character's real gift where it is known.

## Wishes

| What | Official game | Here | Setting |
| --- | --- | --- | --- |
| Banners | A new event banner every three weeks, plus the standard and weapon banners. | One permanent Chronicle banner. | `data/Banners.json` |
| Banner rotation | A new event banner every three weeks. | A new character banner every week (the length can be set in weeks and hours), off by default, without the weapon banners; the Chronicle banner stays as an extra tab. | `bannerRotation`, see [setup.md](setup.md#wish-banners) |

**Chronicle banner** (*晨风之诗*): every 5-star character and weapon up to 7.3 can be picked as the
Epitomized Path target. It costs Intertwined Fates, bought in the shop with Primogems.

**Banner rotation:** the event banners of every version from 1.0 on
run one after another, starting with Venti on the server's first day. After the last one it starts
over. All players see the same banner. The Chronicle banner stays as its own tab between the
rotating banners and the standard banner (`bannerRotation.chronicle`). Intertwined Fates can also
be bought right in the wish screen with Primogems or Genesis Crystals.

## Shops

| What | Official game | Here | Setting |
| --- | --- | --- | --- |
| Artifacts | Only from domains, bosses and chests. | The general store (shop 1004) sells 5-star pieces of every artifact set for 20,000 Mora each, with random substats. | |
| Genesis Crystals | Cost money. | The six packs cost 2,000 to 200,000 Mora, one click each (PC only). | `giftShop.crystals`, `giftShop.crystalCostMora` |
| Blessing of the Welkin Moon | Costs money, 90 Primogems a day. | 10,000 Mora for 30 days. The Primogems per day can be changed. | `giftShop.blessingCostMora`, `giftShop.blessingDailyPrimogems` |
| Gift shop | A few bundles. | Also about 140 rare items of past events for 1,000 Primogems each, each once: gliders, weapon looks, instruments, name cards, small companions. | `giftShop.enabled`, `giftShop.pricePrimogems` |
| Travelling salesman in the Serenitea Pot | Only at the weekend. | All week, with new goods every Monday at 04:00. | |

## Menus and pages

| What | Official game | Here | Setting |
| --- | --- | --- | --- |
| Paimon menu | every icon | Cloud gaming is hidden by default; any icon in the list can be hidden. | `dispatch.hiddenMenuIcons` |
| Feedback button | official support page | This server's own `/feedback` page. | `dispatch.feedbackUrl` |
| Community button | HoYoLAB | This project on GitHub. | `dispatch.communityUrl` |
| Watermark | none | `Grasscutter 7.3.0 \| UID: <uid>` in the bottom right corner. | |

## Card game

| What | Official game | Here | Setting |
| --- | --- | --- | --- |
| Autoplay | Not available. | On PC a button on the table (T, or L3 on a controller), on Android `/cards auto on` in the chat, lets the server play your cards until you log out. Not in Diona's lessons and the first duel against Sucrose. | |
| Strength of the opponents | Set per opponent. | Chosen by this server: weakest in the quest, strongest in the boss duels. | |

## Miliastra Wonderland

| What | Official game | Here | Setting |
| --- | --- | --- | --- |
| Event wishes | One or two at a time. | All 20 at once; each figure sees those with its own outfits. | |
| Next outfit catalogue in the standard wish | Costs a currency. | Free. | |
| Levels from the editor | Reviewed before others can play them. | There for everyone at once, nobody reviews them. | |
| Miliastra Sandbox for the editor | Installed by the official launcher. | The server owner loads it once, GCLauncher gets it from this server. | `data/editor/` |

## Imaginarium Theater

| What | Official game | Here | Setting |
| --- | --- | --- | --- |
| Season | The current one, for a month. | All from July 2024 to December 2026 in turn, a new one every Monday at 04:00. | `theater.season`, `theater.monthly` |
| Number of enemies | Set per fight. | Set by this server where the game data does not say it. | |
| Lent characters | Their own equipment. | The best fitting weapon and Artifacts, chosen by this server. | |
| Lunar Arcana card | The player chooses one. | The server draws it. | |

## Achievements

| What | Official game | Here |
| --- | --- | --- |
| Earning them later | Granted only when they happen. | Missed ones for quests, regions and waypoints are granted at the next login. |

## Quests

| What | Official game | Here | Setting |
| --- | --- | --- | --- |
| Enemies at a quest place | The quest replaces or empties the open-world enemy groups there. | Open-world enemies stay away within 100 m while the step runs. | `questing.monsterFreeRadius`, see [setup.md](setup.md#quests) |

The reason: many quest groups that would do this are missing from the resource packs.
- It applies to steps with a map marker, around the groups the step works with.
- Enemies that belong to a quest, or that a group script adds itself, always spawn.
- Steps that only talk to someone or point at a client-side place are not covered.

## Player commands

| What | Official game | Here |
| --- | --- | --- |
| Oculi | Found one by one on the map. | `/gm oculus collect <region\|all>` puts all of a region into the bag. |

`/gm help` lists what a player can do, see also [setup.md](setup.md#commands).

## Admin commands

The server console and players with the permission can change things the game does not let you
change, for example:
- the World Level with `setprop wl <n> @<uid>`;
- achievements with `achievement grant <id> @<uid>`;
- mails with items with `mail send`.
