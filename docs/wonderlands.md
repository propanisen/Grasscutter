# Build and share Wonderlands

A Wonderland is one JSON file in `resources/Server/Wonderlands`, with an optional picture next to
it. Every file in this folder is on the list in the game (Paimon menu, Miliastra Wonderland, hall).
The resource pack comes with two, "Who Is It?" and "Starfall Run".

There are two ways to build one: with `/build` in the chat, as described here, or with the level
editor of the game, see [The level editor](level-editor.md).

## Play

Choose a Wonderland on the list and press the start button. The search finds names, authors, tags,
the number of a Wonderland and the categories of the game. The clock starts when you leave the
start. A golden circle shows the next checkpoint, a red arch the finish. A fall brings you back to
the last checkpoint. At the end you see your time and get the rewards, once for each Wonderland.
After 10 seconds you are back in the hall; jump down before that for another try.

## Kinds of games

Mix these parts as you like. The game is won when all treasures are collected, all enemies are
defeated and the last checkpoint is reached, whatever of it there is.

| Kind | How to build it |
| --- | --- |
| Parkour | Blocks with gaps, checkpoints on the way, the last one is the finish |
| Treasure hunt | `treasure` at many places and a `time` limit |
| Arena | `team on`, and `enemy` in one or more waves. The next wave comes when the last one is gone |
| Survival | `team on`, some waves and `survive <seconds>`: the waves start again until the time is over |
| Vanishing floor | `vanish <seconds>` on the blocks of a bridge |
| Traps | `danger <metres>` on a block or a flamethrower: too close sends players back |

With `team on` players bring their own characters. With their Wonderland figure they can run, jump
and glide, but not attack.

## Build in the game

Go into the hall and type the commands into the chat with the server. Everything is seen from your
figure: "ahead" is the direction it looks in, rounded to north, east, south or west. Distances are
in metres.

| Command | What it does |
| --- | --- |
| `/build new <name>` | Begins a Wonderland with one platform to stand on |
| `/build find <words>` | Looks for blocks by name, in English and in your language, with their sizes |
| `/build floor <id> [ahead] [up] [right]` | Places a block to walk on, level with your feet |
| `/build put <id> [ahead] [up] [right]` | Places a block that stands on your level |
| `/build copy <count> [ahead] [up] [right]` | Repeats the selected block; without a distance the copies touch |
| `/build pick [ahead]` | Selects the block next to you, or that many metres ahead |
| `/build move <ahead> [up] [right]`, `turn <degrees>`, `remove` | Changes the selected block. A new block is selected by itself |
| `/build undo` | Takes back the last change, up to 50 times |
| `/build start` | Players start where you stand |
| `/build checkpoint [radius]` | A checkpoint where you stand. The last one is the finish |
| `/build checkpoint remove` | Removes the last checkpoint |
| `/build treasure [ahead] [up] [right]` | A coin to collect. `treasure remove` takes the last one away |
| `/build enemy <id> [level] [wave] [ahead] [up] [right]` | An enemy, by the id of the monster. `enemy remove` takes the last one away |
| `/build vanish <seconds>` | The selected block vanishes so long after a step and comes back after 4 seconds; 0 ends it |
| `/build danger <metres>` | Who comes closer to the selected block starts again at the last checkpoint; 0 ends it |
| `/build time <seconds>` | A time limit, 0 for none |
| `/build survive <seconds>` | Holding out so long wins. A fall or a defeat starts it again |
| `/build team on`, `team off` | The own team instead of the Wonderland figure. It leads out once, `/build continue` goes on |
| `/build name`, `intro`, `about`, `category`, `tags`, `author` | The texts of its page. The chat takes short messages only: `/build about + <more>` adds to the text |
| `/build reward <item id> <count>` | A reward for the first time. Needs the permission `player.give` |
| `/build test`, `/build stop` | Tries the way with the clock, or goes back to building |
| `/build save` | Writes the file. The Wonderland is on the list at once |
| `/build leave`, `/build continue` | Back to the hall, and on with the draft later |
| `/build reload` | Reads the files again after you have copied one. Needs the permission `player.build.others` |
| `/build edit <name>`, `/build delete <name>`, `/build list` | Your saved Wonderlands |

Every change is kept as a draft on the server, one for each player. A player can save 20
Wonderlands with up to 1000 blocks each, and only edit the own ones; the permission
`player.build.others` lifts that. If you fall while building, you are back where you gave the last
command. Keep gaps for a running jump at two metres or less.

Besides the blocks of the game there are a few moving parts, for example `/build find flamethrower`,
`wind` or `spikes`. They are listed in `resources/Server/wonderland_parts.json`.

`/build category` takes any text, but the search of the game only knows its own categories, for
example Parkour, Survival Challenge, Action Adventure or Exploration & Puzzle Solving. These are
also shown in the language of each player.

## Share

A level from the editor of the game has further files with the same name, `.level` and `.project`.
They belong together, so share all of them.

Take the file from `resources/Server/Wonderlands`, for example `who_is_it.json`. A picture
with the same name (`who_is_it.jpg` or `.png`) becomes the cover on the list. Put both on
GitHub or anywhere else.

To use a Wonderland somebody else shared, copy the file (and picture) into the same folder of your
server and restart it or use `/build reload`. `ServerUpdate` leaves these files alone. Check the `rewards` in a file from
somebody else before you use it. The server log names a file that cannot be used and says why.

## The file

| Field | Meaning |
| --- | --- |
| `guid` | A number of its own for every Wonderland. Two files with the same number do not work |
| `version` | Goes up with every save |
| `name`, `author`, `description`, `intro`, `category`, `tags`, `published` | Shown on its page |
| `start` | `pos` and `rot` of the start |
| `fallHeight` | Below this height a fall ends |
| `objects` | The blocks: `id`, `pos` and `rot`, and optional `vanish` (seconds) and `danger` (metres) |
| `checkpoints` | In their order: `pos`, `rot` and `radius` |
| `treasures` | Optional: `pos`, and `id` for another object than the coin |
| `enemies` | Optional: `id`, `level`, `pos`, `rot` and `wave`, counted from 1 |
| `timeLimit`, `survive` | Optional: seconds, and `true` when players have to hold out so long |
| `team` | Optional: `true` for the players' own team |
| `rewards` | Optional: `id` and `count` of items |
