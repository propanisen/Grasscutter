# Card game rules

`src/main/resources/gcg/rules.js` holds the rules of the card game: the packages `@gi-tcg/core` and
`@gi-tcg/data` (GNU AGPL v3 or later, see the Credits in the main README), the opponent
(`bot.js`) and the calls the server uses (`main.js`), in one file.

To build it again, e.g. for a new game version, on Linux with Python 3 and internet:

```sh
./build.sh
```

It downloads the packages listed in `build.sh` from the npm registry, checks their checksums and
writes `rules.js` and `VERSIONS.txt`, the list of everything inside with its licence.

`levels.py` reads the special rules of single duels out of their descriptions and prints
`Server/card_game_rules.json` for the resource pack. It lists the ones it does not understand:

```sh
python3 levels.py <resource pack> > <resource pack>/Server/card_game_rules.json
```
